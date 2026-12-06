package com.chronoflip.app.phase3

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class Phase3DomainTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val day = LocalDate.of(2026, 12, 5)
    private val start = day.atStartOfDay(zone).toInstant().toEpochMilli()

    @Test fun dayStatsCountOnlySessionsInSelectedLocalDay() {
        val records = listOf(
            FocusRecord(1, start + 1_000, start + 1_000 + 25 * 60_000, true, 25 * 60_000),
            FocusRecord(2, start + 2_000, start + 2_000 + 5 * 60_000, false, 5 * 60_000),
            FocusRecord(3, start - 86_400_000, start - 86_400_000 + 25 * 60_000, true, 25 * 60_000)
        )
        val stats = FocusStatsAggregator.aggregate(records, StatsPeriod.DAY, day, zone)
        assertEquals(2, stats.sessionCount)
        assertEquals(1, stats.completedCount)
        assertEquals(30 * 60_000L, stats.totalFocusMs)
        assertEquals(0.5, stats.completionRate, 0.0001)
    }

    @Test fun emptyStatsAreZeroAndNeverNan() {
        val stats = FocusStatsAggregator.aggregate(emptyList(), StatsPeriod.MONTH, day, zone)
        assertEquals(0, stats.sessionCount)
        assertEquals(0L, stats.averageCompletedFocusMs)
        assertEquals(0.0, stats.completionRate, 0.0)
    }

    @Test fun invalidRecordsAreIgnored() {
        val records = listOf(FocusRecord(1, start + 100, start, true, 50L))
        val stats = FocusStatsAggregator.aggregate(records, StatsPeriod.DAY, day, zone)
        assertEquals(0, stats.sessionCount)
    }

    @Test fun weatherRequiresOptInAndFreshValidCache() {
        val snapshot = WeatherSnapshot("Dhaka", 28.5, "clear", 10_000L)
        assertNull(WeatherPolicy.usableSnapshot(false, snapshot, 11_000L))
        assertNull(WeatherPolicy.usableSnapshot(true, snapshot, 10_000L + WeatherPolicy.DEFAULT_MAX_AGE_MS + 1))
        assertNull(WeatherPolicy.usableSnapshot(true, snapshot.copy(fetchedAtEpochMs = 12_000L), 11_000L))
        assertEquals(snapshot, WeatherPolicy.usableSnapshot(true, snapshot, 11_000L))
    }

    @Test fun optInsDefaultOff() {
        val optIns = Phase3OptIns()
        assertFalse(optIns.weather)
        assertFalse(optIns.cloudBackup)
        assertFalse(optIns.voiceReminder)
        assertFalse(optIns.ambientSound)
        assertFalse(optIns.liveWallpaper)
        assertFalse(optIns.standbyScreen)
    }
}
