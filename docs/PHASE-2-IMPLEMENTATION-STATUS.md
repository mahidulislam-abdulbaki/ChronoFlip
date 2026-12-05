# Phase 2 (P1) implementation status

This document records source-level work only. Phase 2 is **not accepted as complete** until Android compilation, unit/instrumented tests, lint, and physical-device checks pass.

## Implemented in this source package

- Pomodoro screen uses the shared `PomodoroMachine` state machine (absolute epoch deadline, pause/resume, skip/reset, configurable focus/short/long break durations and cycle size).
- Completed focus blocks are written to Room `pomodoro_sessions`; recent session history is displayed.
- Pomodoro state/deadline is persisted locally so remaining duration is derived from the absolute deadline after process recreation.
- World Clock seeds a small default city set into Room, supports user-entered city + IANA `ZoneId`, persists additions, and supports deletion. DST follows the zone database.
- Home-screen widget provider and RemoteViews layout are registered in the manifest; update cadence is 30 minutes to avoid per-second widget work.
- Floating clock service checks overlay permission; Settings offers permission navigation and start/stop actions.
- Alarm creation supports preset/tag; alarm list offers duplicate and skip-next actions. Skip-next is consumed at the next scheduled occurrence (one-shot alarms are disabled instead).
- Local JSON backup export and restore are exposed through Android Storage Access Framework. Restore validates format/schema and rows before replacing local data in a Room transaction; invalid input leaves the existing database unchanged.
- Room v5 includes world-clock and Pomodoro history tables and alarm enhancement columns.
- **Custom visual preferences are now wired into the Compose app theme:** three local palettes (`mint_dark`, `paper_light`, `midnight`) and three font families (`system`, `serif`, `monospace`) are selectable in Settings and persisted locally. The existing dark-mode preference is respected for non-paper palettes.
- Pure Phase 2 domain source compiles with the locally available Kotlin compiler; executable smoke checks pass for Pomodoro start/pause/resume, focus-cycle transitions, London DST offsets, and crescendo math. XML resources parse successfully.
- Expanded `Phase2DomainTest` coverage for expired deadlines, short/long break cycle, invalid Pomodoro configuration, invalid IANA zones, and DST offset changes.
- Fixed Pomodoro skip semantics: skipping a focus block no longer increments completed-focus count; only a naturally reached focus deadline does. Deadline events are rejected when early or when the machine is paused. Deadline addition uses overflow-checked arithmetic.
- Executed standalone Kotlin smoke harnesses for Pomodoro focus skip vs natural completion, early-deadline rejection, paused skip, crescendo floor/midpoint/end/clamp, and overflow-safe resume/alarm recurrence; all assertions passed.
- Added `AlarmEnhancementsTest` for crescendo floor, midpoint-compatible interpolation, ramp completion, and post-ramp clamp.
- Added `AlarmAudioService` with system alarm ringtone playback, alarm audio attributes, ramp scheduling, persistent foreground notification controls, and automatic timeout; alarm creation UI now persists crescendo enable/duration.
- Hardened backup restore preflight: bounded collection sizes before allocation, constrained alarm/world-clock labels and sort order, and validated timer state/deadline/remaining-time consistency before the Room transaction. Added explicit negative restore cases to the device test plan.
- Fixed post-restore alarm recovery: after a successful transactional restore, stale OS PendingIntents are canceled for both old and restored IDs, then enabled restored alarms are re-scheduled through `AlarmScheduler`. Failed validation/database restore leaves the previous OS schedule untouched.

## Still not verified / not complete

- Alarm crescendo is now wired at source level: the alarm editor exposes an enable switch and 15–300 second ramp; the alarm receiver reads persisted settings and starts a `mediaPlayback` foreground service. The service loops the system alarm ringtone, ramps from 12% to full volume, and provides dismiss/snooze stop paths plus a 10-minute safety timeout. This Android service path still requires Gradle compilation and real-device audio/foreground-service validation.
- Backup export/import round-trip tests and adversarial malformed-file Android tests are documented but remain to be run on Android. The restore UI now rebuilds enabled alarm schedules after a successful restore; this Android path still needs device verification.
- Theme/font integration is source-wired but needs Android build, visual QA, Bangla glyph review, and TalkBack/font-scale checks.
- Full English language switching and localization of all screen strings remain incomplete. Current `values-en` and `values-bn` contain only a small subset of UI labels while most screen copy remains hard-coded Bengali; the Blueprint first-class bilingual requirement is therefore not met.
- Widget launcher installation, resize behavior, and OEM-specific update checks remain device tests.
- Floating overlay drag/position persistence, accessibility review, and OEM-specific permission behavior remain device tests.
- Alarm skip-next, duplicate, reboot/time-change rescheduling, exact-alarm fallback, and crescendo playback require instrumented/device tests. The crescendo ramp math has pure unit coverage; MediaPlayer/foreground-service behaviour is not yet device-verified.
- No Gradle wrapper distribution/executable or Android SDK is present in this working environment; therefore `assembleDebug`, `testDebugUnitTest`, `lintDebug`, Room migration tests, and APK generation have not been run.

## Acceptance gate

Run on an Android build machine:

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

Then test API 26+ devices including at least one Samsung/Xiaomi/Pixel device: Pomodoro process death and deadline recovery; World Clock CRUD and DST; widget add/resize/update; overlay grant/revoke/start/stop; alarm duplicate/skip/reboot/time change; backup export/restore; theme/font selection; TalkBack and font scaling.

## Validation performed in this workspace (2026-12-05)

- `kotlinc Phase2Domain.kt`: PASS.
- Executable Kotlin domain smoke harness: PASS (Pomodoro deadline/pause/resume/cycle, IANA DST offsets, crescendo interpolation).
- XML resource parse: PASS (all app XML resources).
- ZIP archive integrity: PASS after packaging.
- Android Gradle tasks: NOT RUN — no Gradle executable/wrapper distribution or Android SDK is installed in this workspace.
- Physical-device acceptance: NOT RUN.

**Status: Phase 2 source work is packaged, but Phase 2 is NOT fully accepted.** The remaining blockers are Android build/unit/instrumented/lint verification, backup round-trip testing, complete English localization, and physical-device/OEM/audio/accessibility checks. Crescendo playback is now implemented in source but is not yet verified on Android devices. Do not treat this package as a release-ready APK.
- Fixed Pomodoro history timestamps: each focus phase now stores its actual start epoch, preserves it through pause/resume, resets it on a new focus phase, and uses it when writing the completed session. This avoids deriving the start from the *current* focus setting when users change settings mid-session.
- Fixed a widget preference mismatch: the 12/24-hour setting is now mirrored to the legacy `chronoflip` SharedPreferences key consumed by the RemoteViews widget, and changing the setting immediately refreshes placed widgets. This avoids the app clock and home-screen widget showing different hour formats until the next periodic widget update.
