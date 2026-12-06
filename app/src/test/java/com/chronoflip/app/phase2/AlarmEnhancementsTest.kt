package com.chronoflip.app.phase2

import org.junit.Assert.assertEquals
import org.junit.Test

class AlarmEnhancementsTest {
    @Test fun crescendoStartsAtConfiguredFloor() {
        assertEquals(0.15f, AlarmEnhancements.crescendoVolume(0L, 60_000L), 0.0001f)
    }

    @Test fun crescendoReachesMaximumAtRampEnd() {
        assertEquals(1f, AlarmEnhancements.crescendoVolume(60_000L, 60_000L), 0.0001f)
    }

    @Test fun crescendoRemainsAtMaximumAfterRamp() {
        assertEquals(1f, AlarmEnhancements.crescendoVolume(90_000L, 60_000L), 0.0001f)
    }

    @Test fun crescendoSupportsDisabledFullVolumeRamp() {
        assertEquals(1f, AlarmEnhancements.crescendoVolume(0L, 60_000L, start = 1f), 0.0001f)
    }
}
