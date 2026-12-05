package com.chronoflip.app.phase3

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale

/** Focus attempts are recorded; incomplete attempts contribute their actual focused duration. */
data class FocusRecord(
    val id: Long,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val completed: Boolean,
    val focusDurationMs: Long
)

enum class StatsPeriod { DAY, WEEK, MONTH, YEAR }

data class FocusStats(
    val sessionCount: Int,
    val completedCount: Int,
    val totalFocusMs: Long,
    val averageCompletedFocusMs: Long,
    val completionRate: Double
)

/** Pure aggregation logic; caller supplies the user's ZoneId and locale. */
object FocusStatsAggregator {
    fun aggregate(
        records: List<FocusRecord>,
        period: StatsPeriod,
        anchor: LocalDate,
        zoneId: ZoneId,
        locale: Locale = Locale.getDefault()
    ): FocusStats {
        val filtered = records.filter { record ->
            if (record.endedAtEpochMs < record.startedAtEpochMs || record.focusDurationMs < 0L) return@filter false
            val date = Instant.ofEpochMilli(record.startedAtEpochMs).atZone(zoneId).toLocalDate()
            when (period) {
                StatsPeriod.DAY -> date == anchor
                StatsPeriod.WEEK -> {
                    val fields = WeekFields.of(locale)
                    date.get(fields.weekOfWeekBasedYear()) == anchor.get(fields.weekOfWeekBasedYear()) &&
                        date.get(fields.weekBasedYear()) == anchor.get(fields.weekBasedYear())
                }
                StatsPeriod.MONTH -> date.year == anchor.year && date.month == anchor.month
                StatsPeriod.YEAR -> date.year == anchor.year
            }
        }
        val completed = filtered.filter { it.completed }
        val total = filtered.sumOf { it.focusDurationMs }
        val completedTotal = completed.sumOf { it.focusDurationMs }
        return FocusStats(
            sessionCount = filtered.size,
            completedCount = completed.size,
            totalFocusMs = total,
            averageCompletedFocusMs = if (completed.isEmpty()) 0L else completedTotal / completed.size,
            completionRate = if (filtered.isEmpty()) 0.0 else completed.size.toDouble() / filtered.size
        )
    }
}

/** Feature switches default OFF. Enabling a switch is an explicit user action. */
data class Phase3OptIns(
    val weather: Boolean = false,
    val cloudBackup: Boolean = false,
    val voiceReminder: Boolean = false,
    val ambientSound: Boolean = false,
    val liveWallpaper: Boolean = false,
    val standbyScreen: Boolean = false
)

data class WeatherSnapshot(
    val locationLabel: String,
    val temperatureCelsius: Double,
    val conditionCode: String,
    val fetchedAtEpochMs: Long
)

object WeatherPolicy {
    const val DEFAULT_MAX_AGE_MS: Long = 30 * 60 * 1000L

    fun usableSnapshot(
        optInEnabled: Boolean,
        snapshot: WeatherSnapshot?,
        nowEpochMs: Long,
        maxAgeMs: Long = DEFAULT_MAX_AGE_MS
    ): WeatherSnapshot? {
        if (!optInEnabled || snapshot == null || maxAgeMs < 0L) return null
        if (snapshot.fetchedAtEpochMs > nowEpochMs) return null
        if (nowEpochMs - snapshot.fetchedAtEpochMs > maxAgeMs) return null
        if (!snapshot.temperatureCelsius.isFinite()) return null
        return snapshot
    }
}

/** Cloud providers must implement explicit opt-in and never run merely because a session exists. */
interface CloudBackupGateway {
    suspend fun upload(encryptedPayload: ByteArray): CloudBackupResult
    suspend fun download(): ByteArray?
}

sealed interface CloudBackupResult {
    data class Success(val remoteVersion: String) : CloudBackupResult
    data class Failure(val reason: FailureReason) : CloudBackupResult
}

enum class FailureReason { NETWORK_UNAVAILABLE, AUTH_REQUIRED, REMOTE_REJECTED, UNKNOWN }

/** Device capabilities are reported, not promised: AOD support varies by manufacturer/OS. */
data class DisplayCapabilities(
    val supportsDreamService: Boolean,
    val supportsLiveWallpaper: Boolean,
    val supportsAmbientDisplay: Boolean
)
