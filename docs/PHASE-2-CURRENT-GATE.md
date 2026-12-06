# ChronoFlip Phase 2 — current acceptance gate

## Scope
Per CHRONOFLIP Blueprint v2.0, Phase 2 (P1) covers Pomodoro state machine, World Clock, home-screen widget, floating clock, custom theme/font, alarm preset + skip/duplicate, gradual alarm volume, and local backup export.

## Source implementation review
The reviewed source contains implementations for each listed P1 feature. Domain logic and Android UI/service wiring are present. This is a source review, not proof of a working Android build or device behavior.

## Verified in this workspace
- `Phase2Domain.kt` compiles with the installed standalone Kotlin compiler.
- All 5 XML resources parse successfully.
- Existing test inventory: 23 Phase 2 test methods and 14 core test methods are present. Do not report 39/39 passing: the earlier 39-test claim was incorrect. The 23 Phase 2 test result in the handoff came from a temporary standalone JUnit-compatible runner, not Gradle.
- Source archive integrity is checked after packaging.

## Acceptance blockers
1. Full Bangla/English localization and a working language switch are not implemented. `values-bn` and `values-en` are incomplete; much screen copy is hard-coded Bengali.
2. Android Gradle build, Gradle unit tests, lint, APK assembly, Room migration/instrumented tests were not run because this workspace has no Gradle executable/wrapper distribution or Android SDK.
3. Physical-device validation is outstanding: widget placement/resize/OEM updates, floating overlay lifecycle, alarm scheduling/reboot/time changes, crescendo audio foreground service, backup round-trip/restore, accessibility and font scaling.

## Required commands on an Android build host
```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

Then complete `PHASE-2-DEVICE-TEST-PLAN.md` on API 26+ devices. Do not mark Phase 2 accepted or call this archive release-ready until the blockers above pass.
