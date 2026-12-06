# ChronoFlip Phase 3 — final acceptance gate

**Gate: NOT ACCEPTED. Source implementation is substantial, but Phase 3 cannot be called complete or release-ready yet.**

Specification: `CHRONOFLIP Blueprint v2.0.pdf`, Phase 3 / Advanced (P2), Milestone D.

## Blueprint scope and current evidence

| Blueprint item | Current repository evidence | Acceptance status |
|---|---|---|
| Weather | Settings UI, manual coordinates, explicit opt-in, Open-Meteo client, attribution, response bounds | Implemented in source; provider commercial-use approval and device/network QA pending |
| AOD compatibility | Capability caveat documented; no app-controlled universal AOD surface | Compatibility only; OEM/device validation pending |
| Live wallpaper | Android WallpaperService and system-picker entry in Settings | Implemented in source; Android build and physical-device QA pending |
| Standby | DreamService and system settings entry | Implemented in source; Android build and physical-device QA pending |
| Cloud backup | AES-256-GCM encrypted archive primitive, Supabase encrypted-snapshot transport, RLS migration | Partial; project URL/key, Auth/token lifecycle, backup/restore UI, remote test missing |
| Voice reminder | TTS reminder, selected time, boot/time/timezone rescheduling | Implemented in source; device/Doze/TTS QA pending |
| Ambient sound | Locally generated white-noise foreground service; Settings start/stop controls | Implemented in source; permission UX, audio-focus and lifecycle/device QA pending |
| Full statistics | Day/week/month/year aggregation and Compose screen; attempted focus duration persisted | Implemented in source; chart/history completeness and device QA pending |
| Sync | Deterministic merge policy and encrypted snapshot transport | Partial; no record-level multi-device sync, retry/cursor/tombstone lifecycle or conflict UI |

## Checks completed in this environment

- Platform-independent Kotlin Phase 3 domain, encrypted-backup and merge-policy sources compile with `kotlinc`.
- JVM smoke checks for encrypted round-trip, wrong-passphrase rejection and merge behavior passed in the prior validation pass.
- Android XML resources parse successfully (7 files).
- Supabase migration reviewed statically; user-row RLS policies are present. This is not a live database test.
- ZIP archive integrity check passed for the delivered source package.

## Blocking acceptance work

1. **Android build/test:** no Android SDK, `adb`, Gradle executable or Gradle wrapper JAR/scripts are available in this environment. Therefore no APK, Gradle unit-test run, lint, instrumentation test or install test is claimed.
2. **Cloud setup:** create/configure a Supabase project, apply the migration, provide the project HTTPS URL and public anon/publishable key, integrate Supabase Auth and token refresh, and implement user-facing encrypted backup/restore confirmation. Never embed a service-role key. Run a real upload/download/decrypt/restore test.
3. **Multi-device sync:** implement per-entity serialization, durable tombstones, cursor/retry handling, merge application and conflict-resolution UX. The current snapshot gateway is backup transport, not sync.
4. **Weather provider approval:** confirm the app's commercial status and an appropriate Open-Meteo plan/permission before enabling network weather in a commercial distribution. Keep opt-in and attribution.
5. **Device QA:** test AOD compatibility (where supported), wallpaper, Dream/standby, TTS scheduling, ambient audio focus/notification behavior, Doze, reboot and Android 26–35 behavior on physical devices.
6. **Release QA:** run the documented test plan, fix findings, and attach build/test evidence before accepting Milestone D.

## Privacy and platform constraints

- Weather uses manually entered coordinates; no device-location permission is requested.
- Weather network access is opt-in and must remain disabled until provider terms are approved for the distribution model.
- Cloud transfer must remain explicit and send only locally encrypted payloads.
- The backup passphrase is not recoverable by the app; loss of the passphrase means the encrypted archive cannot be restored.
- AOD is OS/OEM-dependent. The app must describe compatibility, not promise universal AOD control.

## Decision

**Phase 3 / Milestone D remains NOT ACCEPTED.** The source package is a development handoff with substantial P2 implementation, not a verified finished APK. Close all blockers above and pass the physical-device and Android build gates before marking Phase 3 complete.

## Final handoff verification (2026-12-05)

- Recompiled the platform-independent Phase 3 domain, merge-policy, and encrypted-backup Kotlin sources with `kotlinc`: PASS.
- Parsed every Android XML resource under `app/src/main`: PASS.
- Confirmed the repository CI workflow provisions JDK 17, Android SDK 35, and Gradle 8.9, then runs `testDebugUnitTest`, `lintDebug`, and `assembleDebug`; these CI jobs have not been executed from this environment.
- Repacked the complete source repository and checked ZIP integrity: PASS.

The acceptance decision remains **NOT ACCEPTED** until CI produces a passing Android build/test artifact, the owner supplies/configures a Supabase project and Auth flow for a real encrypted backup/restore test, a complete multi-device sync implementation is integrated and tested, weather commercial terms are approved for the distribution model, and the device QA matrix is executed. These require project-owner decisions, external services, or physical devices and cannot be truthfully marked complete from this offline source-only environment.
