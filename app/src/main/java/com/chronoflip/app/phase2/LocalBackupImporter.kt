package com.chronoflip.app.phase2

import android.content.Context
import androidx.room.withTransaction
import com.chronoflip.app.data.AlarmEntity
import com.chronoflip.app.data.ChronoDatabase
import com.chronoflip.app.data.PomodoroSessionEntity
import com.chronoflip.app.data.StopwatchLapEntity
import com.chronoflip.app.data.TimerRecordEntity
import com.chronoflip.app.data.WorldClockEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.ZoneId

/** Strict, local-only importer. Validates the complete document before replacing local rows. */
class LocalBackupImporter(context: Context) {
    private val database = ChronoDatabase.get(context)

    suspend fun restore(json: String) = withContext(Dispatchers.IO) {
        require(json.length <= 5_000_000) { "Backup file is too large" }
        val root = JSONObject(json)
        require(root.optString("format") == "chronoflip-backup") { "Not a ChronoFlip backup" }
        require(root.optInt("schemaVersion", -1) == 1) { "Unsupported backup schema" }
        val alarmArray = root.optJSONArray("alarms") ?: error("Missing alarms array")
        val clocksArray = root.optJSONArray("worldClocks") ?: error("Missing worldClocks array")
        val sessionsArray = root.optJSONArray("pomodoroSessions") ?: error("Missing pomodoroSessions array")
        val lapsArray = root.optJSONArray("stopwatchLaps") ?: error("Missing stopwatchLaps array")

        // Bound collection sizes before allocating entity lists from an untrusted file.
        require(alarmArray.length() <= 10_000) { "Too many alarms in backup" }
        require(clocksArray.length() <= 1_000) { "Too many world clocks in backup" }
        require(sessionsArray.length() <= 100_000) { "Too many Pomodoro sessions in backup" }
        require(lapsArray.length() <= 250_000) { "Too many stopwatch laps in backup" }

        val alarms = (0 until alarmArray.length()).map { i ->
            val o = alarmArray.getJSONObject(i)
            val hour = o.getInt("hour"); val minute = o.getInt("minute")
            val repeatMask = o.optInt("repeatDaysMask", 0)
            val crescendoDuration = o.optLong("crescendoDurationMs", 60_000L)
            require(hour in 0..23 && minute in 0..59) { "Invalid alarm time at index $i" }
            require(repeatMask in 0..127) { "Invalid repeat mask at index $i" }
            require(crescendoDuration in 1_000L..3_600_000L) { "Invalid crescendo duration at index $i" }
            val label = o.getString("label")
            require(label.isNotBlank() && label.length <= 160) { "Invalid alarm label at index $i" }
            val presetName = o.optString("presetName").takeUnless { it == "null" || it.isBlank() }
            require(presetName == null || presetName.length <= 80) { "Invalid alarm preset at index $i" }
            val triggerAt = o.getLong("triggerAtEpochMs")
            require(triggerAt > 0L) { "Invalid alarm trigger at index $i" }
            AlarmEntity(
                id = o.getLong("id"), label = label, hour = hour, minute = minute,
                triggerAtEpochMs = triggerAt, repeatDaysMask = repeatMask,
                scheduledDate = o.optString("scheduledDate").takeUnless { it == "null" || it.isBlank() },
                enabled = o.optBoolean("enabled", true),
                presetName = presetName,
                skipNext = o.optBoolean("skipNext", false), crescendoEnabled = o.optBoolean("crescendoEnabled", false),
                crescendoDurationMs = crescendoDuration
            )
        }
        val clocks = (0 until clocksArray.length()).map { i ->
            val o = clocksArray.getJSONObject(i)
            val zone = o.getString("zoneId"); ZoneId.of(zone)
            val id = o.getString("id"); val city = o.getString("cityName")
            require(id.isNotBlank() && id.length <= 128 && city.isNotBlank() && city.length <= 120) { "Invalid world clock at index $i" }
            val order = o.optInt("sortOrder", i)
            require(order >= 0) { "Invalid world clock order at index $i" }
            WorldClockEntity(id, city, zone, order)
        }
        val sessions = (0 until sessionsArray.length()).map { i ->
            val o = sessionsArray.getJSONObject(i)
            val phase = o.getString("phase")
            require(phase in setOf("FOCUS_RUNNING", "SHORT_BREAK_RUNNING", "LONG_BREAK_RUNNING", "FOCUS", "SHORT_BREAK", "LONG_BREAK")) { "Invalid Pomodoro phase at index $i" }
            val started = o.getLong("startedAtEpochMs"); val ended = o.getLong("endedAtEpochMs")
            require(started > 0L && ended >= started) { "Invalid Pomodoro timestamps at index $i" }
            val count = o.optInt("completedFocusCount", 0)
            require(count >= 0) { "Invalid Pomodoro count at index $i" }
            PomodoroSessionEntity(o.getLong("id"), phase, started, ended, count, o.optBoolean("completed", false))
        }
        val laps = (0 until lapsArray.length()).map { i ->
            val o = lapsArray.getJSONObject(i)
            StopwatchLapEntity(sessionId = o.getString("sessionId"), lapIndex = o.getInt("lapIndex"), elapsedMs = o.getLong("elapsedMs"))
        }
        val timer = root.optJSONObject("timer")?.let { o ->
            val label = o.optString("label", "Timer")
            val duration = o.getLong("durationMs")
            val endAt = o.optLong("endAtEpochMs")
            val pausedRemaining = o.optLong("pausedRemainingMs")
            val state = o.optString("state", "READY")
            require(label.isNotBlank() && label.length <= 160) { "Invalid timer label" }
            require(duration > 0L && endAt >= 0L && pausedRemaining in 0L..duration) { "Invalid timer duration or remaining time" }
            require(state in setOf("READY", "RUNNING", "PAUSED")) { "Invalid timer state" }
            require((state == "RUNNING" && endAt > 0L) || (state != "RUNNING" && endAt == 0L)) { "Timer deadline does not match its state" }
            require((state == "PAUSED" && pausedRemaining > 0L) || (state != "PAUSED" && pausedRemaining == 0L)) { "Paused timer remaining time does not match its state" }
            TimerRecordEntity(label = label, durationMs = duration, endAtEpochMs = endAt,
                pausedRemainingMs = pausedRemaining, state = state,
                updatedAtEpochMs = o.optLong("updatedAtEpochMs", System.currentTimeMillis()))
        }
        require(alarms.map { it.id }.distinct().size == alarms.size) { "Duplicate alarm IDs" }
        require(clocks.map { it.id }.distinct().size == clocks.size) { "Duplicate world clock IDs" }
        require(laps.all { it.sessionId.isNotBlank() && it.lapIndex >= 0 && it.elapsedMs >= 0 }) { "Invalid stopwatch lap" }
        require(laps.map { it.sessionId to it.lapIndex }.distinct().size == laps.size) { "Duplicate stopwatch lap" }
        require(sessions.map { it.id }.distinct().size == sessions.size) { "Duplicate Pomodoro session IDs" }
        require(sessions.all { it.endedAtEpochMs >= it.startedAtEpochMs }) { "Invalid Pomodoro session time" }
        require(alarms.all { it.id >= 0L }) { "Invalid alarm ID" }
        require(sessions.all { it.id >= 0L }) { "Invalid Pomodoro session ID" }
        require(timer == null || (timer.durationMs > 0L && timer.endAtEpochMs >= 0L && timer.pausedRemainingMs >= 0L)) { "Invalid timer record" }

        database.withTransaction {
            val dao = database.chronoDao()
            dao.clearAlarms(); dao.clearWorldClocks(); dao.clearPomodoroHistory(); dao.clearAllLaps(); dao.clearTimer()
            alarms.forEach { dao.upsertAlarm(it) }
            clocks.forEach { dao.upsertWorldClock(it) }
            sessions.forEach { dao.upsertPomodoroSession(it) }
            laps.forEach { dao.upsertLap(it) }
            if (timer != null) dao.upsertTimer(timer)
        }
    }
}
