package com.chronoflip.app.phase2

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Pure Pomodoro state machine. Deadlines are epoch milliseconds, never decrement-only counters. */
enum class FocusPhase { READY, FOCUS_RUNNING, SHORT_BREAK_RUNNING, LONG_BREAK_RUNNING, PAUSED, COMPLETED }
enum class FocusAction { START, PAUSE, RESUME, SKIP, RESET, DEADLINE_REACHED }

data class PomodoroConfig(
    val focusMs: Long = 25 * 60_000L,
    val shortBreakMs: Long = 5 * 60_000L,
    val longBreakMs: Long = 20 * 60_000L,
    val cycleSize: Int = 4
) {
    init { require(focusMs > 0 && shortBreakMs > 0 && longBreakMs > 0 && cycleSize > 0) }
}

data class PomodoroState(
    val phase: FocusPhase = FocusPhase.READY,
    val completedFocusCount: Int = 0,
    val endAtEpochMs: Long = 0L,
    val pausedRemainingMs: Long = 0L,
    val lastPhase: FocusPhase = FocusPhase.FOCUS_RUNNING
)

object PomodoroMachine {
    /** True when a transition begins a new focus block, not when resuming a paused focus block. */
    fun startsNewFocus(previous: PomodoroState, next: PomodoroState): Boolean {
        val previousEffective = if (previous.phase == FocusPhase.PAUSED) previous.lastPhase else previous.phase
        val nextEffective = if (next.phase == FocusPhase.PAUSED) next.lastPhase else next.phase
        return nextEffective == FocusPhase.FOCUS_RUNNING && previousEffective != FocusPhase.FOCUS_RUNNING
    }
    fun transition(state: PomodoroState, action: FocusAction, now: Long, config: PomodoroConfig): PomodoroState = when (action) {
        FocusAction.START -> {
            require(state.phase == FocusPhase.READY || state.phase == FocusPhase.COMPLETED)
            running(FocusPhase.FOCUS_RUNNING, now, config.focusMs, state.completedFocusCount)
        }
        FocusAction.PAUSE -> {
            require(isRunning(state.phase))
            state.copy(phase = FocusPhase.PAUSED, pausedRemainingMs = (state.endAtEpochMs - now).coerceAtLeast(0), lastPhase = state.phase, endAtEpochMs = 0)
        }
        FocusAction.RESUME -> {
            require(state.phase == FocusPhase.PAUSED)
            val left = state.pausedRemainingMs.coerceAtLeast(0)
            state.copy(phase = state.lastPhase, endAtEpochMs = Math.addExact(now, left), pausedRemainingMs = 0)
        }
        FocusAction.SKIP -> advance(state, now, config, completedNaturally = false)
        FocusAction.DEADLINE_REACHED -> {
            require(isRunning(state.phase)) { "Only a running phase can reach its deadline" }
            require(now >= state.endAtEpochMs) { "Pomodoro deadline has not been reached" }
            advance(state, now, config, completedNaturally = true)
        }
        FocusAction.RESET -> PomodoroState()
    }

    fun remainingMs(state: PomodoroState, now: Long): Long = when {
        isRunning(state.phase) -> (state.endAtEpochMs - now).coerceAtLeast(0)
        state.phase == FocusPhase.PAUSED -> state.pausedRemainingMs.coerceAtLeast(0)
        else -> 0L
    }

    private fun advance(s: PomodoroState, now: Long, c: PomodoroConfig, completedNaturally: Boolean): PomodoroState {
        val currentPhase = if (s.phase == FocusPhase.PAUSED) s.lastPhase else s.phase
        val completed = s.completedFocusCount +
            if (completedNaturally && currentPhase == FocusPhase.FOCUS_RUNNING) 1 else 0
        val next = when (currentPhase) {
            FocusPhase.READY, FocusPhase.COMPLETED -> FocusPhase.FOCUS_RUNNING
            FocusPhase.PAUSED -> FocusPhase.FOCUS_RUNNING
            FocusPhase.FOCUS_RUNNING -> if (completed % c.cycleSize == 0) FocusPhase.LONG_BREAK_RUNNING else FocusPhase.SHORT_BREAK_RUNNING
            FocusPhase.SHORT_BREAK_RUNNING, FocusPhase.LONG_BREAK_RUNNING -> FocusPhase.FOCUS_RUNNING
        }
        val duration = when (next) {
            FocusPhase.FOCUS_RUNNING -> c.focusMs
            FocusPhase.SHORT_BREAK_RUNNING -> c.shortBreakMs
            FocusPhase.LONG_BREAK_RUNNING -> c.longBreakMs
            else -> 0L
        }
        return running(next, now, duration, completed)
    }

    private fun running(phase: FocusPhase, now: Long, duration: Long, count: Int) =
        PomodoroState(phase, count, Math.addExact(now, duration), 0L, phase)
    private fun isRunning(p: FocusPhase) = p == FocusPhase.FOCUS_RUNNING || p == FocusPhase.SHORT_BREAK_RUNNING || p == FocusPhase.LONG_BREAK_RUNNING
}

data class WorldClockEntry(val id: String, val cityName: String, val zoneId: String, val sortOrder: Int = 0) {
    init { require(id.isNotBlank() && cityName.isNotBlank()); ZoneId.of(zoneId) }
    fun formatted(epochMs: Long, pattern: String = "HH:mm:ss · dd MMM", locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofPattern(pattern, locale).withZone(ZoneId.of(zoneId)).format(Instant.ofEpochMilli(epochMs))
}

object AlarmEnhancements {
    fun nextEnabledOccurrence(triggerAt: Long, now: Long, repeatIntervalMs: Long = 24 * 60 * 60_000L): Long {
        require(repeatIntervalMs > 0)
        if (triggerAt > now) return triggerAt
        val missed = Math.subtractExact(now, triggerAt)
        val intervals = Math.addExact(missed / repeatIntervalMs, 1L)
        val advance = Math.multiplyExact(intervals, repeatIntervalMs)
        return Math.addExact(triggerAt, advance)
    }
    fun crescendoVolume(elapsedMs: Long, rampDurationMs: Long, start: Float = 0.15f, end: Float = 1f): Float {
        require(rampDurationMs > 0 && start in 0f..1f && end in 0f..1f)
        val fraction = (elapsedMs.toFloat() / rampDurationMs).coerceIn(0f, 1f)
        return start + (end - start) * fraction
    }
}
