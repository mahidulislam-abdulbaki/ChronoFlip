# Phase 2 handoff — 2026-12-05

## Scope and source implementation

The Phase 2 scope in `CHRONOFLIP Blueprint v2.0` is the P1 feature set: Pomodoro state machine, world clock, home-screen widget, floating clock, custom theme/font, alarm preset plus skip-next/duplicate, gradual alarm volume, and local backup export. The source package contains implementations for these items, including:

- Pomodoro focus/short-break/long-break transitions, configurable durations and cycle size, pause/resume, deadline-based recovery, and completed-focus history in Room.
- IANA `ZoneId` world clocks with DST-aware formatting, add/remove, and seeded cities.
- A battery-conscious `RemoteViews` clock widget with a configurable 12/24-hour display.
- An opt-in floating clock overlay guarded by the Android overlay permission.
- Persisted color palettes and font selections.
- Alarm labels/presets, duplicate, skip-next, and crescendo volume ramp integration.
- Local JSON export/import through the Storage Access Framework. Import validates the document before a Room transaction and rebuilds alarm schedules after restore.

## Validation evidence available in this workspace

- **23/23 Phase 2-focused JVM test methods passed** (`Phase2DomainTest` and `AlarmEnhancementsTest`) using a temporary local JUnit-compatible runner. The repository contains 14 additional pre-existing core-domain test methods; they are not included in that 23-test result. This is not an Android Gradle test run.
- `Phase2Domain.kt` compiles with the installed local Kotlin compiler.
- All six XML resources under `app/src/main` parse successfully.
- ZIP archive integrity is checked after packaging.
- The repository includes `.github/workflows/android.yml` to run Android unit tests, lint, and debug assembly on a configured GitHub Actions runner.

## Acceptance still blocked / outstanding

This workspace has no Gradle executable or wrapper distribution and no Android SDK / `android.jar`; therefore these tasks were **not run here**:

- `gradle testDebugUnitTest`
- `gradle lintDebug`
- `gradle assembleDebug`
- Room migration tests and Android backup export/import round-trip + malformed-input tests.
- Physical-device acceptance for alarm audio/foreground service, exact-alarm permission fallback, reboot/time/timezone rescheduling, widget install/resize/update, overlay permission/start/stop, theme/font rendering, TalkBack, font scaling, and Bangla glyphs across API 26+ and OEM variants.

The English and Bangla resource files currently contain only a small subset of labels; most screens still contain hard-coded Bengali text. Complete English localization and a user-selectable language switch remain unfinished, so the Blueprint requirement that Bangla and English be first-class languages is not met yet. The Blueprint calls for Bangla and English as first-class languages, with full translation in P1.

## Phase 2 status

**Source implementation: present. Release acceptance: not yet passed.** No APK is represented as built, and no Android-device validation is claimed. Run the included CI workflow on a configured Android environment, resolve any build/lint failures, complete localization and the outstanding acceptance tests, then update this handoff with the actual evidence.

## Scope boundary

Blueprint v2.0 places Weather, AOD, live wallpaper, standby, cloud backup, voice reminder, ambient sound, full statistics, and sync in Phase 3 / P2. They are intentionally outside Phase 2.
