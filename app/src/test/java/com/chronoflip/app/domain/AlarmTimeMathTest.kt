package com.chronoflip.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class AlarmTimeMathTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long = Calendar.getInstance(utc).apply {
        set(year, month, day, hour, minute, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test fun oneShotMovesToTomorrowWhenTimeHasPassed() {
        assertEquals(at(2026, Calendar.DECEMBER, 5, 7, 30), AlarmTimeMath.nextOccurrence(7, 30, 0, at(2026, Calendar.DECEMBER, 4, 8, 0), utc))
    }

    @Test fun selectedWeekdaySkipsUnselectedDays() {
        // 4 Dec 2026 is Friday; choose Monday only.
        val mondayMask = 1 shl Calendar.MONDAY
        assertEquals(at(2026, Calendar.DECEMBER, 7, 7, 30), AlarmTimeMath.nextOccurrence(7, 30, mondayMask, at(2026, Calendar.DECEMBER, 4, 8, 0), utc))
    }

    @Test fun selectedTodayIsUsedWhenTimeIsStillAhead() {
        val fridayMask = 1 shl Calendar.FRIDAY
        assertEquals(at(2026, Calendar.DECEMBER, 4, 9, 0), AlarmTimeMath.nextOccurrence(9, 0, fridayMask, at(2026, Calendar.DECEMBER, 4, 8, 0), utc))
    }

    @org.junit.Test fun `specific date creates exact local alarm time`() {
        val zone = java.util.TimeZone.getTimeZone("UTC")
        val actual = AlarmTimeMath.atDate("2026-12-05", 7, 30, zone)
        val expected = java.time.LocalDate.of(2026, 12, 5).atTime(7, 30).atZone(java.time.ZoneId.of("UTC")).toInstant().toEpochMilli()
        org.junit.Assert.assertEquals(expected, actual)
    }

    @org.junit.Test(expected = IllegalArgumentException::class) fun `invalid specific date is rejected`() {
        AlarmTimeMath.atDate("2026-02-30", 7, 30, java.util.TimeZone.getTimeZone("UTC"))
    }
    @Test fun matchingWeekdayAtExactCurrentMinuteMovesToNextWeek() {
        val fridayMask = 1 shl Calendar.FRIDAY
        assertEquals(
            at(2026, Calendar.DECEMBER, 11, 9, 0),
            AlarmTimeMath.nextOccurrence(9, 0, fridayMask, at(2026, Calendar.DECEMBER, 4, 9, 0), utc)
        )
    }

    @Test fun dailyAlarmSelectsNextDayWhenCurrentMinuteHasPassed() {
        val everyDayMask = (Calendar.SUNDAY..Calendar.SATURDAY).fold(0) { mask, day -> mask or (1 shl day) }
        assertEquals(
            at(2026, Calendar.DECEMBER, 5, 7, 0),
            AlarmTimeMath.nextOccurrence(7, 0, everyDayMask, at(2026, Calendar.DECEMBER, 4, 7, 0), utc)
        )
    }

    @Test fun invalidClockFieldsAreRejected() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            AlarmTimeMath.nextOccurrence(24, 0, 0, at(2026, Calendar.DECEMBER, 4, 0, 0), utc)
        }
    }

}
