package com.chronoflip.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StopwatchMathTest {
    @Test fun runningTimeUsesMonotonicDelta() {
        assertEquals(7_500L, StopwatchMath.elapsedMs(2_500L, 10_000L, 15_000L))
    }
    @Test fun pausedTimeDoesNotAddRunningDelta() {
        assertEquals(4_000L, StopwatchMath.elapsedMs(4_000L, 0L, 15_000L))
    }
    @Test fun rebootInvalidatesOldMonotonicStart() {
        assertTrue(StopwatchMath.wasRebooted(90_000L, 2_000L))
        assertFalse(StopwatchMath.wasRebooted(2_000L, 90_000L))
        assertEquals(3_000L, StopwatchMath.elapsedMs(3_000L, 90_000L, 2_000L))
    }
}
