package com.chronoflip.app.domain

/** Stopwatch arithmetic based on Android elapsedRealtime() (monotonic time). */
object StopwatchMath {
    fun elapsedMs(accumulatedMs: Long, startedAtElapsedMs: Long, nowElapsedMs: Long): Long {
        val runningDelta = if (startedAtElapsedMs > 0L && nowElapsedMs >= startedAtElapsedMs) {
            nowElapsedMs - startedAtElapsedMs
        } else 0L
        return accumulatedMs.coerceAtLeast(0L) + runningDelta
    }

    /** A persisted monotonic timestamp from before reboot is invalid after reboot. */
    fun wasRebooted(startedAtElapsedMs: Long, nowElapsedMs: Long): Boolean =
        startedAtElapsedMs > 0L && nowElapsedMs < startedAtElapsedMs
}
