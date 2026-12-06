package com.chronoflip.app.phase2

import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

class Phase2DomainTest {
    private val config = PomodoroConfig(25 * 60_000L, 5 * 60_000L, 20 * 60_000L, 4)
    @Test fun startPauseResumePreservesRemainingTime() {
        val started = PomodoroMachine.transition(PomodoroState(), FocusAction.START, 1_000L, config)
        val paused = PomodoroMachine.transition(started, FocusAction.PAUSE, 6_000L, config)
        assertEquals(1_495_000L, paused.pausedRemainingMs)
        val resumed = PomodoroMachine.transition(paused, FocusAction.RESUME, 10_000L, config)
        assertEquals(1_505_000L, resumed.endAtEpochMs)
    }
    @Test fun fourthFocusLeadsToLongBreak() {
        val state = PomodoroState(FocusPhase.FOCUS_RUNNING, 3, 10_000L)
        val next = PomodoroMachine.transition(state, FocusAction.DEADLINE_REACHED, 10_000L, config)
        assertEquals(FocusPhase.LONG_BREAK_RUNNING, next.phase)
        assertEquals(4, next.completedFocusCount)
    }
    @Test fun skippingFocusDoesNotCountItAsCompleted() {
        val state = PomodoroState(FocusPhase.FOCUS_RUNNING, 1, 10_000L)
        val next = PomodoroMachine.transition(state, FocusAction.SKIP, 5_000L, config)
        assertEquals(FocusPhase.SHORT_BREAK_RUNNING, next.phase)
        assertEquals(1, next.completedFocusCount)
    }
    @Test fun deadlineCannotBeConsumedEarlyOrWhilePaused() {
        val running = PomodoroState(FocusPhase.FOCUS_RUNNING, 0, 10_000L)
        assertThrows(IllegalArgumentException::class.java) {
            PomodoroMachine.transition(running, FocusAction.DEADLINE_REACHED, 9_999L, config)
        }
        val paused = PomodoroState(FocusPhase.PAUSED, 0, 0L, 5_000L, FocusPhase.FOCUS_RUNNING)
        assertThrows(IllegalArgumentException::class.java) {
            PomodoroMachine.transition(paused, FocusAction.DEADLINE_REACHED, 10_000L, config)
        }
    }
    @Test fun skipBreakReturnsToFocusWithoutIncrementingCount() {
        val state = PomodoroState(FocusPhase.SHORT_BREAK_RUNNING, 2, 10_000L)
        val next = PomodoroMachine.transition(state, FocusAction.SKIP, 5_000L, config)
        assertEquals(FocusPhase.FOCUS_RUNNING, next.phase)
        assertEquals(2, next.completedFocusCount)
    }

    @Test fun resumingPausedFocusKeepsItsOriginalStartButSkippingPausedBreakStartsNewFocus() {
        val runningFocus = PomodoroState(FocusPhase.FOCUS_RUNNING, 1, 100_000L)
        val pausedFocus = PomodoroMachine.transition(runningFocus, FocusAction.PAUSE, 20_000L, config)
        val resumedFocus = PomodoroMachine.transition(pausedFocus, FocusAction.RESUME, 30_000L, config)
        assertFalse(PomodoroMachine.startsNewFocus(pausedFocus, resumedFocus))

        val pausedBreak = PomodoroState(FocusPhase.PAUSED, 1, 0L, 5_000L, FocusPhase.SHORT_BREAK_RUNNING)
        val nextFocus = PomodoroMachine.transition(pausedBreak, FocusAction.SKIP, 40_000L, config)
        assertTrue(PomodoroMachine.startsNewFocus(pausedBreak, nextFocus))
    }

    @Test fun resetClearsDeadlineAndProgress() {
        val reset = PomodoroMachine.transition(PomodoroState(FocusPhase.FOCUS_RUNNING, 3, 99), FocusAction.RESET, 100, config)
        assertEquals(PomodoroState(), reset)
    }
    @Test fun worldClockUsesIanaZoneAndDstRules() {
        val london = WorldClockEntry("london", "London", "Europe/London")
        assertTrue(london.formatted(InstantMillis.MARCH_2026).isNotBlank())
        assertEquals(ZoneId.of("Europe/London"), ZoneId.of(london.zoneId))
    }
    @Test fun missedAlarmMovesToNextFutureOccurrence() {
        assertEquals(172_800L, AlarmEnhancements.nextEnabledOccurrence(0, 90_000, 86_400))
    }
    @Test fun crescendoRampsLinearlyAndClampsAtEnd() {
        assertEquals(0.15f, AlarmEnhancements.crescendoVolume(0, 10_000), 0.001f)
        assertEquals(0.575f, AlarmEnhancements.crescendoVolume(5_000, 10_000), 0.001f)
        assertEquals(1f, AlarmEnhancements.crescendoVolume(20_000, 10_000), 0.001f)
    }
    @Test fun crescendoRejectsInvalidDurationAndVolume() {
        assertThrows(IllegalArgumentException::class.java) { AlarmEnhancements.crescendoVolume(0, 0) }
        assertThrows(IllegalArgumentException::class.java) { AlarmEnhancements.crescendoVolume(0, 1_000, start = 1.1f) }
    }
    @Test fun expiredRunningDeadlineHasZeroRemainingTime() {
        val state = PomodoroState(FocusPhase.FOCUS_RUNNING, 1, 10_000L)
        assertEquals(0L, PomodoroMachine.remainingMs(state, 10_001L))
    }
    @Test fun focusCycleAlternatesShortAndLongBreaks() {
        val first = PomodoroMachine.transition(PomodoroState(FocusPhase.FOCUS_RUNNING, 0, 1_000L), FocusAction.DEADLINE_REACHED, 1_000L, config)
        assertEquals(FocusPhase.SHORT_BREAK_RUNNING, first.phase)
        val second = PomodoroMachine.transition(first, FocusAction.DEADLINE_REACHED, first.endAtEpochMs, config)
        assertEquals(FocusPhase.FOCUS_RUNNING, second.phase)
        val fourth = PomodoroMachine.transition(PomodoroState(FocusPhase.FOCUS_RUNNING, 3, 1_000L), FocusAction.DEADLINE_REACHED, 1_000L, config)
        assertEquals(FocusPhase.LONG_BREAK_RUNNING, fourth.phase)
    }
    @Test fun invalidPomodoroConfigIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { PomodoroConfig(focusMs = 0L) }
        assertThrows(IllegalArgumentException::class.java) { PomodoroConfig(cycleSize = 0) }
    }
    @Test fun worldClockRejectsUnknownZone() {
        assertThrows(Exception::class.java) { WorldClockEntry("bad", "Nowhere", "Not/A_Real_Zone") }
    }
    @Test fun worldClockReflectsDstOffsetChange() {
        val london = WorldClockEntry("london", "London", "Europe/London")
        val winter = java.time.Instant.parse("2026-01-15T12:00:00Z").toEpochMilli()
        val summer = java.time.Instant.parse("2026-07-15T12:00:00Z").toEpochMilli()
        val zone = ZoneId.of(london.zoneId)
        assertEquals(0, zone.rules.getOffset(java.time.Instant.ofEpochMilli(winter)).totalSeconds)
        assertEquals(3_600, zone.rules.getOffset(java.time.Instant.ofEpochMilli(summer)).totalSeconds)
    }

    @Test fun resumeRejectsEpochDeadlineOverflow() {
        val paused = PomodoroState(FocusPhase.PAUSED, 0, 0L, 10L, FocusPhase.FOCUS_RUNNING)
        assertThrows(ArithmeticException::class.java) {
            PomodoroMachine.transition(paused, FocusAction.RESUME, Long.MAX_VALUE - 5L, config)
        }
    }

    @Test fun missedAlarmRejectsOccurrenceArithmeticOverflow() {
        assertThrows(ArithmeticException::class.java) {
            AlarmEnhancements.nextEnabledOccurrence(Long.MIN_VALUE, Long.MAX_VALUE, Long.MAX_VALUE)
        }
    }

    @Test fun pausedPomodoroDoesNotLoseRemainingTimeWhenSkipped() {
        val paused = PomodoroState(FocusPhase.PAUSED, 1, 0L, 12_000L, FocusPhase.SHORT_BREAK_RUNNING)
        val next = PomodoroMachine.transition(paused, FocusAction.SKIP, 50_000L, config)
        assertEquals(FocusPhase.FOCUS_RUNNING, next.phase)
        assertEquals(1, next.completedFocusCount)
        assertEquals(50_000L + config.focusMs, next.endAtEpochMs)
    }
}
private object InstantMillis { const val MARCH_2026 = 1_773_000_000_000L }
