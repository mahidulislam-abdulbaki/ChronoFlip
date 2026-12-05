# ChronoFlip Privacy Notice (development draft)

**Status:** Development draft — not a final legal privacy policy. Last reviewed: 2026-12-05.

## Current prototype behavior

ChronoFlip is designed to work offline by default. It does not include advertising, analytics, crash reporting or account creation by default. The manifest declares `INTERNET` solely to support the optional, user-triggered Weather request and the prepared cloud-backup transport. Weather is off by default and requires the user to enter coordinates and tap the fetch action. No Android location permission is requested and no GPS lookup occurs. Ambient white noise is generated locally and does not record microphone audio.

Cloud backup is not configured to run automatically. The Supabase adapter requires a project URL, public anon key and a signed-in user's access token supplied by the host app; only an encrypted backup envelope should be uploaded. No service-role key belongs in the Android app. A live Supabase project and authentication UI are not included in this prototype.

## Permissions

- `INTERNET`: optional Weather fetch and future user-initiated cloud backup only.
- `POST_NOTIFICATIONS`: alarm/voice/ambient foreground notifications; Android 13+ requires runtime consent.
- `SCHEDULE_EXACT_ALARM`: user-scheduled alarms and reminders; Android special app access applies.
- `RECEIVE_BOOT_COMPLETED`: restore scheduled reminders after boot/time changes.
- `VIBRATE`: alarm vibration.
- `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK`: user-started ambient audio playback with a persistent notification.
- `SYSTEM_ALERT_WINDOW`: optional floating clock overlay.

No location permission, microphone permission, advertising ID, or analytics permission is declared.

## Provider disclosures

Weather uses Open-Meteo when the user enables it and requests a refresh. The UI displays provider attribution. Open-Meteo's public free API is non-commercial; commercial distribution requires an appropriate plan/permission. Confirm current terms before release.

Cloud backup is a prepared integration, not an active configured service. If configured, encrypted snapshots are stored in the project's Supabase table under row-level security tied to the authenticated user. The user's backup passphrase is not stored; losing it makes the encrypted backup unrecoverable.

## Storage and deletion

App data is stored locally in app-private storage and Room. Uninstalling generally removes app-private data, subject to Android backup/restore behavior. A configured remote backup must be deleted through an authenticated deletion flow; that UI is not yet implemented.

## Contact and release requirement

A public privacy contact address has not yet been established. Add a monitored project contact before public distribution. Before publication, verify the final merged manifest, transitive SDKs, storage, backup rules, network traffic, logs and Play Data Safety declarations against the exact release artifact. This draft is not legal advice.
