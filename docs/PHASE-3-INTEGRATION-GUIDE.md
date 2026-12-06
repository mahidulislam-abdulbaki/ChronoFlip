# Phase 3 integration guide

## Weather (Open-Meteo)

`OpenMeteoWeatherClient` requests current temperature and WMO weather code for **manually supplied coordinates**. It does not use Android location APIs. Only call it after the user explicitly enables Weather. Display `Open-Meteo` attribution next to the result and link to https://open-meteo.com/ . Cache through `WeatherPolicy`; do not fetch on every render.

Important provider gate: Open-Meteo's public free API is for non-commercial use and its data is CC BY 4.0 with attribution. A commercial ChronoFlip distribution needs an appropriate commercial plan/permission. The client is implemented but the feature must remain disabled until the app's commercial status and applicable terms are confirmed.

## Supabase encrypted backup

1. Create a Supabase project and apply `supabase/migrations/202612050001_user_backups.sql`.
2. Configure the app with the project HTTPS URL and publishable/anon key.
3. Integrate Supabase Auth and supply the signed-in user's short-lived access token to `SupabaseBackupGateway`.
4. Before upload, serialize the app backup and encrypt it with `EncryptedBackup.encrypt(payload, passphrase)`; upload only the encrypted envelope. On restore, download and decrypt locally.
5. Never embed a service-role key. Do not upload unless the user has explicitly opted in and requested/scheduled a backup.

This adapter stores one encrypted snapshot per authenticated user. It is backup/restore transport, **not** record-level multi-device synchronization. `SyncMergePolicy` remains a merge primitive; a full sync engine needs per-entity serialization, tombstone persistence, cursor/retry handling, and conflict UX.

## Ambient sound

`AmbientSoundService` generates white noise locally; it does not record microphone audio or access the network. Start it only after an explicit user action using `startForegroundService(Intent(context, AmbientSoundService::class.java))`. Stop using an intent with `AmbientSoundService.ACTION_STOP`. Android 13+ notification permission and foreground-service restrictions must be handled by the UI before start.

## Platform display features

Live wallpaper and DreamService are exposed through Android system pickers/settings. They cannot force an app surface into every OEM's AOD. Validate on physical devices and describe AOD as compatibility only.

## Security hardening added in this update

- `SupabaseBackupGateway` rejects uploads that do not match the ChronoFlip encrypted-envelope header and validates downloaded rows before returning bytes to the restore layer. Decryption/authentication remains local through `EncryptedBackup.decrypt`.
- `EncryptedBackup.isEncryptedEnvelope` is a format sanity check, not a substitute for AES-GCM authentication; callers must still decrypt and handle `BackupDecryptionException` before restoring any data.
- A regression test covers encrypted-envelope validation and plaintext rejection.

## Supabase adapter hardening note

The gateway now accepts only a root HTTPS project URL (no embedded credentials, path, query, or fragment), rejects malformed publishable/anon keys, and caps response-body reads. Supply a short-lived Supabase Auth access token through the caller callback. This remains a transport adapter; it does not provide sign-in, token refresh, backup scheduling, restore confirmation UI, or record-level sync.
