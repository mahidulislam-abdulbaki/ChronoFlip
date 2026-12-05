# ChronoFlip

An original, privacy-first, offline-first Android clock app based on **CHRONOFLIP Blueprint v2.0**.

> **Current state (2026-12-05):** Phase 2 / P1 source implementation is present, including Pomodoro, World Clock, widget, floating clock, alarm enhancements, themes/fonts, and local backup. Phase 2 is **not yet accepted or release-ready**: Android Gradle build/lint, backup round-trip, complete English localization, and physical-device/OEM/accessibility/audio checks remain outstanding. The 23 existing pure Phase 2 domain test methods pass under a local runner, but the Android Gradle test task has not run. See `docs/PHASE-2-IMPLEMENTATION-STATUS.md` and `docs/PHASE-2-VALIDATION-REPORT.md`.

## Stack and project identity

- Kotlin, Jetpack Compose, Material 3
- Android `minSdk 26`, `compileSdk 35`, `targetSdk 35` (re-check Play target requirements before release)
- Provisional namespace/application ID: `com.chronoflip.app`
- Gradle Android Plugin 8.7.3 / Kotlin 2.0.21; Gradle 8.9; JDK 17
- Apache License 2.0 for original project source; third-party licenses remain separate

The namespace is provisional. Confirm control/ownership and trademark availability before publishing. No GitHub remote repository has been created by this local project preparation.

## Phase 0 artifacts

- Architecture, privacy/network, DI, design-token and license ADRs in `docs/adr/`
- Exact alarm and widget API desk-spike report in `docs/spikes/`
- Design token seed in `docs/architecture/`
- CI workflow in `.github/workflows/android.yml`
- Bug/feature issue templates and pull-request checklist
- Development privacy notice in `PRIVACY.md`
- Phase 0 gate tracker in `docs/PHASE-0-CHECKLIST.md`
- Environment verification and explicit build blockers in `docs/PHASE-0-ENVIRONMENT-VERIFICATION.md`

## Build

Requirements: JDK 17, Android SDK Platform 35, Android Build Tools 35.0.0 and Gradle 8.9.

```bash
gradle --no-daemon testDebugUnitTest
gradle --no-daemon lintDebug
gradle --no-daemon assembleDebug
```

This starter does **not** include the official Gradle Wrapper scripts/JAR because Gradle could not be installed or downloaded in the authoring environment. Generate and commit a wrapper from a trusted Gradle 8.9 installation before asking contributors to use `./gradlew`. The build has not been executed here: this environment has no Gradle installation or Android SDK, and DNS/network access to the official distribution hosts failed. Do not treat a ZIP integrity check or CI workflow definition as proof that the Android project compiles.

## Project layout

```text
app/                         Android application module (current prototype)
core/                        Planned shared-core boundary (not a Gradle module yet)
feature/                     Planned feature boundary (not Gradle modules yet)
docs/adr/                    Accepted engineering decisions
 docs/spikes/                 Platform API desk-spike report
 docs/architecture/           Design-system notes
.github/workflows/            Android CI skeleton
.github/ISSUE_TEMPLATE/       Bug and feature templates
```

The current prototype keeps implementation in one `:app` module. The intended future boundaries are documented in ADR 0001; this is not presented as a completed multi-module architecture.

## Phase 1 implementation snapshot (not release certification)

The app currently includes a Compose clock (12/24-hour, seconds, theme, Bangla digits and a fade transition), DataStore preferences with SharedPreferences migration, Room-backed one-shot, weekday-repeating and specific-date alarms, boot/time/time-zone rescheduling, a five-minute snooze notification action, deadline-based Room-persisted timer with ongoing notification pause/stop actions, and a monotonic stopwatch with Room-backed laps. Pomodoro and World Clock remain outside Phase 1 navigation.

**Phase 1 is not complete or release-ready.** Alarm editing, per-alarm sound/volume/vibration controls, ringing/full-screen dismiss UI, a true split-flap rotation and reduced-motion preference, full English/Bangla resource localization, comprehensive accessibility, foreground-service evaluation, and device validation remain. The exact current list and release gate are in `docs/PHASE-1-IMPLEMENTATION-STATUS.md`.

## Privacy

See `PRIVACY.md` and ADR 0002. The current manifest intentionally has no `INTERNET` permission. The privacy notice is a development draft; final declarations must be based on the release artifact's actual behavior.

## Phase gates

Phase 0/1/2 acceptance is not certified until Android unit tests, lint, debug assembly, CI, and relevant device checks are recorded. Phase 2 scope and remaining acceptance blockers are tracked in `docs/PHASE-2-IMPLEMENTATION-STATUS.md` and `docs/PHASE-2-DEVICE-TEST-PLAN.md`.

## Phase 3 / P2 status

Phase 3 work is in progress, not accepted. The current source includes focus-statistics aggregation, opt-in weather-cache policy, encrypted portable backup primitives, and deterministic sync conflict resolution. It does not yet include a live weather screen/provider, cloud service/authentication, end-to-end sync, TTS reminder UI/scheduling, ambient-sound playback integration, live-wallpaper service, DreamService standby UI, or full statistics UI/charts. See `docs/PHASE-3-IMPLEMENTATION-STATUS.md` and `docs/PHASE-3-DEVICE-TEST-PLAN.md`.


### Phase 3 progress (not release-ready)

Phase 3 now includes encrypted backup primitives, deterministic sync merge policy, timezone-aware focus statistics and a statistics screen, an opt-in live wallpaper, an opt-in Android standby/DreamService clock, and a daily opt-in Text-to-Speech reminder. Weather provider and cloud backend are not configured. Ambient sound, full sync, AOD guarantees, richer analytics, Android build/lint, and device QA remain outstanding. See `docs/PHASE-3-IMPLEMENTATION-STATUS.md`.
