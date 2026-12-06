# Changelog

## 0.1.0 — Initial prototype
- Added Compose clock, one-shot alarm, end-time timer, stopwatch/laps, Pomodoro and world clock.
- Added local settings and project architecture/privacy documentation.
- Advanced network and device-dependent features remain roadmap items.

## Unreleased — Phase 1 implementation update

- Migrated clock preferences to Preferences DataStore with legacy SharedPreferences migration.
- Added Bangla-digit display preference.
- Added daily repeating alarms and Room database migration for repeat rules.
- Added Room-backed timer records and stopwatch lap persistence.
- Added a Settings action to request Android 13+ notification permission.
- Updated Phase 1 status and device test plan; build/device verification remains outstanding.


## Unreleased — Phase 1 implementation update

- Added selectable weekday recurrence for alarms and centralized local-time recurrence calculation.
- Added five-minute snooze action to alarm notifications and enabled channel vibration.
- Added ongoing timer countdown notification with pause and stop actions; timer state remains Room/deadline-backed.
- Added a Compose fade transition for clock digits (not the full split-flap animation).
- Added alarm recurrence unit tests and updated Phase 1 status/release-gate documentation.
- Build, lint, Gradle unit tests and device tests remain unverified in the current environment.


## Unreleased — Phase 1 continuation

- Added optional ISO-8601 specific-date alarms alongside one-shot and weekday recurrence.
- Added Room schema migration 3 → 4 for persisted scheduled dates.
- Added local-date/time-zone conversion and validation for date-specific alarms.
- Added smoke coverage for valid/invalid date alarms and weekday recurrence.
- Updated Phase 1 status and README to distinguish implemented work from release blockers.
