package com.chronoflip.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TimerMathTest {
    @Test fun remainingTimeUsesAbsoluteDeadline() {
        assertEquals(4_000L, TimerMath.remainingMs(10_000L, 6_000L))
    }
    @Test fun expiredTimerNeverReturnsNegativeTime() {
        assertEquals(0L, TimerMath.remainingMs(5_000L, 6_000L))
    }
    @Test fun zeroAndNegativeDeadlinesClampToZero() {
        assertEquals(0L, TimerMath.remainingMs(0L, 0L))
        assertEquals(0L, TimerMath.remainingMs(-5L, 0L))
    }
    @Test fun negativePausedDurationCannotCreatePastDeadline() {
        assertEquals(6_000L, TimerMath.resumeDeadline(6_000L, -500L))
    }
    @Test fun resumeCreatesNewDeadlineFromPausedDuration() {
        assertEquals(9_000L, TimerMath.resumeDeadline(6_000L, 3_000L))
    }
}
