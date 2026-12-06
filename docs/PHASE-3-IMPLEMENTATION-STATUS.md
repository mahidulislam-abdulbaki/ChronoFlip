# ChronoFlip Phase 3 (Advanced / P2) — implementation status

Date: 2026-12-05  
Baseline: `ChronoFlip-Phase2-current-reviewed.zip`  
Specification: `CHRONOFLIP Blueprint v2.0.pdf`, Phase 3 / Advanced (P2), Milestone D.

## Scope from the blueprint

Phase 3 is the Advanced (P2) milestone and names: Weather, AOD compatibility, live wallpaper, standby, cloud backup, voice reminder, ambient sound, full statistics, and sync. These are distinct from Phase 2 (Pomodoro, world clock, widget, floating clock, theme/font, alarm enhancements, local backup export).

## Implemented in this increment

- Added `phase3/Phase3Domain.kt` with a timezone-aware focus-statistics aggregation core (day/week/month/year), invalid-record filtering, and safe empty-state calculations.
- Added weather cache policy that refuses data unless the feature is explicitly opted in, the cache is fresh, the timestamp is not in the future, and the temperature is finite.
- Added default-off Phase 3 opt-in model for weather, cloud backup, voice reminder, ambient sound, live wallpaper, and standby display.
- Added cloud-backup gateway contract and explicit failure categories; it does not upload anything without a concrete provider implementation and an explicit caller action.
- Added display capability model so AOD/live-wallpaper/standby availability is reported as device capability rather than promised universally.
- Added five Phase 3 domain tests.


## Additional Android integrations in this increment

- Added a Compose focus-statistics screen with day/week/month/year selection, local-date navigation, total/completed focus sessions, focus duration, average duration, and completion ratio. It reads persisted Pomodoro history and uses the timezone-aware aggregator. Current Room history stores completed focus sessions only, so the completion ratio is not yet a meaningful abandoned-session rate; this limitation is disclosed in the screen.
- Added an opt-in live clock wallpaper service. It draws a simple digital clock only while the wallpaper is visible and is selected through Android's live-wallpaper picker.
- Added an opt-in Android DreamService standby clock. It is user-started through Android's system screensaver/Dream settings and is not forced onto AOD.
- Added a daily voice reminder using Android Text-to-Speech, a user-selected time, and a persisted message. It does not request microphone access or record audio; it is restored after boot/time/timezone broadcasts.
- Added manifest declarations and wallpaper metadata for the platform services.

These Android framework integrations have **not** been compiled by Gradle or exercised on a device in this environment. OEM support, TTS voice availability, Doze delivery, battery use, accessibility, and Android 26–current behavior remain unverified.

## Validation

- `kotlinc app/src/main/java/com/chronoflip/app/phase3/Phase3Domain.kt -d /tmp/phase3-domain.jar`: PASS.
- Android Gradle build, unit-test task, lint, APK install, and device testing: NOT RUN. The environment has no Gradle executable/wrapper distribution or Android SDK.

## Not complete — acceptance blockers

The following Phase 3 integrations remain **incomplete**: live weather provider/UI and permission UX; actual AOD compatibility integration; encrypted cloud backup provider/authentication/conflict resolution; ambient sound playback/focus integration; richer statistics including abandoned sessions/charts; end-to-end sync UI and reconciliation.

These are not safely inferable from the blueprint alone. Before implementation, the project owner must select/approve a weather data provider and cloud-sync backend, their privacy/data-retention terms, encryption/key-management model, and whether location-based weather is desired. No API keys, accounts, endpoints, or backend are invented here. Network/location permissions remain absent until the provider and opt-in UX are approved.

## Privacy and platform constraints

- All P2 feature switches default OFF.
- No weather request or cloud transfer is initiated by this domain layer.
- Weather can be designed around manual city selection; device location is not assumed.
- AOD support is OS/OEM-dependent and must be capability-checked on real devices.
- Cloud backup requires an explicit threat model, encryption design, deletion/export policy, and provider review before release.
- Audio and voice features require notification/audio-focus/background-execution checks on supported Android versions.

## Gate decision

**Phase 3 is NOT complete and Milestone D is NOT accepted.** This increment is a tested-at-source-level domain foundation, not a finished advanced feature release. Complete the listed integrations, then run Gradle tests/lint/build and real-device Doze, AOD, wallpaper, audio, weather opt-in, backup/restore, and sync-conflict QA.

## Additional implementation in the follow-up increment

- Added a portable encrypted backup envelope (`EncryptedBackup`) using PBKDF2-HMAC-SHA256 (210,000 iterations) and AES-256-GCM with authenticated header, random salt and nonce. It enforces a 12-character minimum passphrase, bounded payload size, version/KDF validation, and fails closed on tampering or incorrect passphrases. The passphrase is not stored; users must retain it separately.
- Added deterministic record merge policy (`SyncMergePolicy`): newest revision wins, deletion tombstones win timestamp ties, device ID breaks remaining ties, and output ordering is stable. This is a conflict-resolution primitive only; it is not a network sync implementation.
- Added tests for encrypted round-trip, wrong passphrase, tamper detection, short passphrase rejection, newer-revision selection and tombstone tie-breaking.
- Re-ran local Kotlin compilation for the Phase 3 domain, encryption and merge classes: PASS.
- Ran a JVM smoke test covering encrypted round-trip, wrong-passphrase rejection and sync merge: PASS.

## Provider and release decisions still required

- Weather: Open-Meteo is a possible provider, but its no-key API is stated to be for non-commercial use and its data requires visible CC BY 4.0 attribution. Commercial use requires a commercial plan. The project owner must confirm whether ChronoFlip will be commercial before this provider is enabled. No location permission is needed for manual city/coordinate entry.
- Cloud sync: no backend URL, account/authentication model, retention/deletion policy, or key recovery design has been selected. The encryption envelope and merge policy are ready as primitives, but there is no remote upload/download implementation. A passphrase-protected archive cannot recover itself if the user loses the passphrase.
- AOD: the blueprint treats this as OS/OEM compatibility, not a guarantee that an app can force content onto every always-on display.

**Current gate remains NOT ACCEPTED.** The Phase 3 additions are source-level components, not proof of full P2 feature completion. Android Gradle build, lint, instrumented tests, provider/backend integration, and real-device QA remain unverified.

## Additional provider/audio implementation (2026-12-05)

- Added `OpenMeteoWeatherClient`: manual-coordinate current weather fetch, WMO condition mapping, bounded HTTP timeouts, and no device-location dependency. It is not wired to a finished user-facing weather screen. Keep disabled until commercial-use terms are approved; show provider attribution.
- Added `SupabaseBackupGateway`: HTTPS PostgREST upload/download adapter that uses a caller-supplied authenticated access token and public anon key. It uploads only the encrypted envelope when the caller encrypts it first. Added a user-isolated RLS SQL migration. Authentication UI/token refresh, project configuration, end-to-end restore UX, and live backend verification are not included.
- Added local generated white-noise `AmbientSoundService` with foreground notification and stop action. It is not yet wired to a complete settings/control UI or focus-session lifecycle.
- Added `INTERNET` permission for the opt-in network features. No location permission was added.
- Added `docs/PHASE-3-INTEGRATION-GUIDE.md` with setup and provider gates.

These source additions do not close Milestone D. Android Gradle build, lint, unit/instrumentation test execution, actual Supabase project test, weather attribution/commercial approval, user-facing opt-in screens, multi-device sync engine, and physical-device AOD/wallpaper/standby/audio tests remain outstanding.


## Latest integration pass (2026-12-05)

- Wired a manual-coordinate Weather panel into Settings with explicit opt-in, user-entered place/latitude/longitude, request-on-tap behavior, visible Open-Meteo attribution, and no GPS/location permission. Commercial use remains blocked pending provider plan/permission confirmation.
- Wired Ambient Sound start/stop controls into Settings; Android 13+ notification permission is checked before foreground playback starts.
- Added Room migration 5→6 and persisted `focusDurationMs`; Pomodoro now records both completed and skipped/reset focus attempts while pause/resume does not create a false attempt. Statistics aggregate actual focus time across all recorded attempts.
- Added the `ColumnInfo(defaultValue = "0")` schema default to match the Room migration.
- Updated the privacy notice to reflect opt-in Weather networking and local ambient sound.
- Re-ran pure Kotlin core compile/smoke tests (encrypted round-trip, merge tombstone, stats) and parsed all Android XML resources: PASS.

Still NOT accepted: Supabase project/Auth token wiring and actual remote backup/restore test; user-facing cloud backup setup/restore; record-level multi-device sync; final Android Gradle build/lint/instrumented tests; physical-device AOD/wallpaper/Dream/voice/audio testing; and commercial Weather provider approval. The repository has no Gradle wrapper scripts/JAR and this runtime has no Android SDK.

## Latest QA increment (2026-12-05)

- Added regression tests for Open-Meteo WMO condition mapping (clear, cloud, rain, snow, storm) and unknown/malformed codes.
- Rechecked Supabase migration policies: authenticated users can only select/insert/update/delete their own row; anonymous role has no table grants. This is a static SQL review, not a live Supabase execution.
- Rechecked that Weather uses manually entered coordinates and has no location permission, and that its switch defaults off.
- Acceptance remains blocked on external project credentials, provider/commercial approval, a full record-level sync workflow, Android SDK/Gradle execution, and real-device tests. Static checks do not establish runtime success.

## Latest hardening pass (2026-12-05)

- Hardened Supabase project URL parsing: HTTPS only, host required, embedded credentials/path/query/fragment rejected; publishable/anon key must be non-empty and contain no whitespace.
- Bounded Supabase response-body reads to avoid unbounded memory consumption from malformed/oversized remote responses.
- Recompiled the platform-independent Phase 3 Kotlin core and reparsed all 7 Android XML resources: PASS.
- Revalidated the integration ZIP archive: PASS.

This does not establish Android app compilation or live backend correctness. Supabase Auth integration/configuration, backup/restore UX, multi-device record sync, provider/commercial approval, and physical-device validation remain release gates. The local environment still has no Android SDK, adb, or Gradle executable/wrapper.

## Additional weather transport hardening

- Weather response reads are now bounded to 256 KiB and non-2xx responses fail before parsing; this limits accidental or hostile oversized payload consumption.
- This is a source-level hardening change only. It does not resolve the provider's commercial-use approval requirement or replace real network/device testing.
