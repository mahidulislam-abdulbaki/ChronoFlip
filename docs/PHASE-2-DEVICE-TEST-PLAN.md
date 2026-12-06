# Phase 2 device test plan

- [ ] Fresh install and upgrade from the previous Room schema to v5 without data loss.
- [ ] Pomodoro: start, pause, resume, skip, reset, focus-cycle long break, process kill, deadline expiry, and history persistence.
- [ ] World Clock: add valid IANA zones, reject invalid zone IDs, delete entries, verify DST transitions.
- [ ] Widget: add to launcher, resize, verify time/date, verify bounded update cadence and no per-second polling.
- [ ] Floating Clock: denied permission path, grant permission, start, stop, revoke permission, rotate/restart app, inspect overlay behavior.
- [ ] Alarm: create one-shot/repeating alarms, duplicate, skip next occurrence, reboot/time/timezone changes, exact-alarm denied fallback.
- [ ] Backup: export through system document picker, inspect JSON, verify no secrets or network data are included.
- [ ] Backup restore: round-trip a populated database; reject wrong format/schema, oversized documents/collections, duplicate IDs/laps, invalid IANA zones, invalid timer states/deadlines, and malformed rows without changing existing data.
- [ ] Accessibility: TalkBack labels, large font scale, contrast, touch targets, reduced motion.
- [ ] Run `testDebugUnitTest`, `lintDebug`, and `assembleDebug` on a configured Android SDK machine.
