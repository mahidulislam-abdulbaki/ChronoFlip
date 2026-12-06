package com.chronoflip.app.phase2

import android.content.Context
import com.chronoflip.app.data.ChronoDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Produces a portable, local-only JSON snapshot. Caller writes it through ACTION_CREATE_DOCUMENT. */
class LocalBackupExporter(private val context: Context) {
    suspend fun createJson(): String = withContext(Dispatchers.IO) {
        val dao = ChronoDatabase.get(context).chronoDao()
        val alarms = JSONArray().apply {
            dao.allAlarms().forEach { a -> put(JSONObject().apply {
                put("id", a.id); put("label", a.label); put("hour", a.hour); put("minute", a.minute)
                put("triggerAtEpochMs", a.triggerAtEpochMs); put("repeatDaysMask", a.repeatDaysMask)
                put("scheduledDate", a.scheduledDate ?: JSONObject.NULL); put("enabled", a.enabled)
                put("presetName", a.presetName ?: JSONObject.NULL); put("skipNext", a.skipNext)
                put("crescendoEnabled", a.crescendoEnabled); put("crescendoDurationMs", a.crescendoDurationMs)
            }) }
        }
        val worldClocks = JSONArray().apply {
            dao.worldClocks().forEach { c -> put(JSONObject().apply {
                put("id", c.id); put("cityName", c.cityName); put("zoneId", c.zoneId); put("sortOrder", c.sortOrder)
            }) }
        }
        val laps = JSONArray().apply {
            dao.allLaps().forEach { l -> put(JSONObject().apply {
                put("sessionId", l.sessionId); put("lapIndex", l.lapIndex); put("elapsedMs", l.elapsedMs)
            }) }
        }
        val timer = dao.timer()?.let { t -> JSONObject().apply {
            put("label", t.label); put("durationMs", t.durationMs); put("endAtEpochMs", t.endAtEpochMs)
            put("pausedRemainingMs", t.pausedRemainingMs); put("state", t.state); put("updatedAtEpochMs", t.updatedAtEpochMs)
        } } ?: JSONObject.NULL
        val sessions = JSONArray().apply {
            dao.pomodoroHistory().forEach { p -> put(JSONObject().apply {
                put("id", p.id); put("phase", p.phase); put("startedAtEpochMs", p.startedAtEpochMs)
                put("endedAtEpochMs", p.endedAtEpochMs); put("completedFocusCount", p.completedFocusCount); put("completed", p.completed)
            }) }
        }
        JSONObject().apply {
            put("format", "chronoflip-backup"); put("schemaVersion", 1)
            put("exportedAtEpochMs", System.currentTimeMillis())
            put("alarms", alarms); put("worldClocks", worldClocks); put("pomodoroSessions", sessions)
            put("stopwatchLaps", laps); put("timer", timer)
        }.toString(2)
    }
}
