package com.chronoflip.app.domain

/** Deadline-based timer arithmetic; safe across process recreation and wall-clock reads. */
object TimerMath {
    fun remainingMs(endAtEpochMs: Long, nowEpochMs: Long): Long = (endAtEpochMs - nowEpochMs).coerceAtLeast(0L)
    fun resumeDeadline(nowEpochMs: Long, pausedRemainingMs: Long): Long = nowEpochMs + pausedRemainingMs.coerceAtLeast(0L)
}
