# Phase 3 device validation plan

Run only on dedicated test devices and test accounts; never use personal backup data.

| Area | Required checks |
|---|---|
| Weather | Feature OFF causes zero requests; manual-city path works without location; denied permission path remains usable; stale cache is labelled/ignored; offline/error states are clear. |
| AOD / standby | Detect unsupported devices; verify burn-in mitigation, low refresh/power behaviour, screen-off lifecycle, and exit/re-entry. |
| Live wallpaper | Preview, set, replace, remove; battery and memory profiling; no unexpected network access. |
| Cloud backup / sync | Explicit consent, encryption at rest/in transit, key loss, auth expiry, offline retry, duplicate/conflict handling, restore rollback, remote deletion. |
| Voice reminder | TTS unavailable/muted, language mismatch, notification permission denied, Doze, reboot, exact-alarm fallback, cancellation. |
| Ambient sound | Audio focus, interruption by calls/alarms, pause/resume, stop on force-stop, battery and memory use. |
| Statistics | Day/week/month/year boundaries, timezone/DST changes, empty data, incomplete sessions, large history, export consistency. |
| Privacy | Inspect manifest, network traffic, logs, backups, data deletion, and consent revocation. |

Record Android version, device/OEM, battery mode, permission state, expected result, actual result, and logs for every run.
