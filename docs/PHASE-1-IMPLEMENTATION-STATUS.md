# Phase 1 (MVP / P0) implementation status

Blueprint basis: `CHRONOFLIP Blueprint v2.0.pdf`, especially Phase 1 / P0, sections 4.1–4.4, 6.2, 6.4, 9.1–9.5.

## Implemented in this source update

- Main navigation contains Clock, Alarm, Timer, Stopwatch and Settings. Pomodoro and World Clock remain out of Phase 1 navigation.
- Clock supports 12/24-hour display, seconds visibility, light/dark theme, and an optional Bangla-digit display.
- Clock preferences now use Preferences DataStore. A `SharedPreferencesMigration` migrates the existing `chronoflip` preference file so existing settings are retained.
- Alarm records are stored in Room. One-shot and user-selected weekday repeating alarms can be created. A pure `AlarmTimeMath` helper calculates the next local occurrence; the receiver schedules the next occurrence. Boot/time/time-zone recovery recalculates active alarm deadlines. Exact-alarm denial falls back to inexact scheduling; exact delivery is not promised without permission.
- Alarm notification includes a five-minute snooze action; alarm notification channel enables vibration. Per-alarm sound/volume/vibration controls, edit flow and full-screen ringing UI are still missing.
- Timer uses absolute `endAtEpochMs`, supports start/pause/resume/reset, persists its record in Room, and retains SharedPreferences compatibility for the existing boot receiver. An ongoing countdown notification exposes pause/stop actions; expiry clears persisted timer state and posts an expiry notification when notification permission is available. This is not a foreground service.
- Stopwatch supports start/pause/resume/reset and centisecond display. It uses `elapsedRealtime()` and boot-count detection. Lap records are now stored in Room and loaded by session.
- Notification permission can be requested from Settings on Android 13+. The app remains offline-first and has no INTERNET permission.
- Room migrations upgrade the existing version-1 database through version 4: timer records (1→2), alarm repeat mask (2→3), and scheduled-date support (3→4).

## Still not complete / release blockers

- Alarm P0 is partially implemented: one-shot, selected weekdays, specific dates, boot/time/time-zone recovery and five-minute snooze exist. Per-alarm sound/volume/vibration controls, robust ringing/dismiss UI and edit flow remain outstanding.
- Timer ongoing notification with pause/stop actions is present in source, but it is not a foreground service and has not been verified under process death, notification denial or current Android background-execution rules. Confirm whether the chosen notification-only behavior satisfies the final P0 acceptance criteria.
- Stopwatch lap timestamps are persisted and displayed. The current list shows cumulative lap timestamps; explicit split-duration presentation is still needed. Fastest/slowest/average are Phase 2.
- Bangla/English infrastructure is incomplete: the UI is still predominantly hard-coded Bengali. The current Bangla UI preference is migrated/stored but a full English resource translation and language switching are not complete.
- Flip digits now fade between values using Compose `AnimatedContent`; this is not the blueprint's two-half split-flap rotation. Reduced-motion preference and performance tuning are not complete.
- Accessibility audit (TalkBack labels, touch targets, contrast, font scaling, reduced motion) is not complete.
- Alarm editing, per-alarm sound/volume/vibration controls, dismiss/ringing UI and a full-screen alarm experience are not implemented. Snooze is a five-minute notification action only.
- Timer ongoing notification actions have not been tested against process death, notification denial, OEM background restrictions or Android 14/15 foreground-service policy. A dedicated foreground-service implementation remains a release consideration.
- Alarm/timer edge cases and Room migration have not been verified on physical devices or an emulator. Alarm recurrence tests are authored but not executed under Gradle here.
- No successful Gradle build, unit-test run, lint run, APK install or device smoke test has been performed in this environment. Do not mark Phase 1 complete until these pass.

## Verification blockers and required release gate

The working environment has no Gradle executable/distribution, Gradle wrapper JAR, Android SDK (`android.jar`), emulator or attached Android device. Network/DNS access needed to obtain Gradle/SDK dependencies is unavailable. The available Java runtime is JDK 21, while the project/CI target is JDK 17. Compile/runtime correctness therefore cannot be certified here.

On a machine with JDK 17, Android SDK Platform 35 and network access, run:

```bash
gradle --no-daemon testDebugUnitTest
gradle --no-daemon lintDebug
gradle --no-daemon assembleDebug
```

The repository CI workflow installs Gradle 8.9 and runs the same checks. Fix all failures and verify GitHub Actions is green. Then execute `docs/PHASE-1-DEVICE-TEST-PLAN.md` on API 26, 31, 33, 34 and a current Android release. Record actual device/model/build and pass/fail evidence. In particular verify exact-alarm grant/denial, notification grant/denial, reboot/time/time-zone changes, timer process death/reboot/expiry, stopwatch laps/reboot, Room migration from the previous app database, and accessibility.

**Status: Phase 1 remains IN PROGRESS. Source includes the core clock, alarm, timer and stopwatch flows, but multiple P0 acceptance items and all build/device verification remain open. Do not describe this repository as a completed MVP.**
