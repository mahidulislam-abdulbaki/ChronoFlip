# Phase 0 platform spike report

- Date: 2026-12-04
- Status: Desk spike completed; device/API execution pending
- Basis: ChronoFlip Blueprint v2.0 §§6–8

## 1. Exact alarm API

### Proposed approach

- Use `AlarmManager.setExactAndAllowWhileIdle()` only for user-visible alarm occurrences that genuinely require exact timing.
- On Android 12+ check `canScheduleExactAlarms()` before scheduling. If unavailable, explain the special access and offer the system settings route; do not catch `SecurityException` and report success.
- Provide an inexact `setAndAllowWhileIdle()` fallback only when the user accepts that delivery may be delayed. Clearly distinguish this from exact alarm behavior.
- Persist alarm definitions independently of PendingIntent instances. Rebuild schedules after `BOOT_COMPLETED`, `TIME_SET` and `TIMEZONE_CHANGED`; recompute local wall-clock occurrences using the saved recurrence rule and current time zone.
- On Android 13+, request `POST_NOTIFICATIONS` contextually. Notification denial must be visible and must not be mistaken for a successfully delivered notification.

### Findings / risks

- Exact-alarm special access is user- and OS-controlled. Android 14+ fresh installs targeting modern SDKs can start with `SCHEDULE_EXACT_ALARM` access denied; this must be checked at runtime.
- Exact alarms are not a guarantee against OEM power management, device-off state or every vendor restriction. Do not promise guaranteed wake-up behavior.
- `USE_EXACT_ALARM` is policy-restricted; do not switch to it without a Play policy eligibility review.
- Current prototype has only a one-shot scheduling path and a placeholder boot receiver. This spike does not validate that implementation.

### Validation still required

- Android 8/API 26, Android 12/API 31, Android 13/API 33, Android 14/API 34 and current target device tests.
- Permission granted/denied/revoked, Doze, reboot, manual clock change, timezone change, DST boundary and OEM battery restriction scenarios.

## 2. Home-screen widget: Glance vs RemoteViews

| Criterion | Glance | RemoteViews |
|---|---|---|
| Authoring | Compose-like Kotlin DSL | Android RemoteViews API and XML layouts |
| Compose reuse | Higher conceptual reuse; not the same as rendering a normal Compose screen | Low; separate widget layout required |
| Platform behavior | Still backed by AppWidget/RemoteViews constraints | Direct platform widget API |
| Complexity | Convenient for Kotlin-first UI, but adds Glance dependency and API-specific limitations | More verbose, mature platform baseline and explicit control |
| Update cadence | Subject to AppWidget host/OS limits | Same OS/host limits; cannot guarantee per-second updates |

### Decision for the spike

Choose **RemoteViews for the first ChronoFlip widget** because the initial widget is a simple time/date display, predictable platform behavior and low dependency surface matter more than Compose-like authoring. Re-evaluate Glance if the widget interaction/layout complexity grows.

### Constraints

- Do not promise per-second home-screen updates; design for minute-level refresh and user-triggered refresh where appropriate.
- Use `AppWidgetProvider`, `RemoteViews`, `updatePeriodMillis` within platform limits, and explicit refresh scheduling only where justified by battery impact.
- Test multiple launchers, resize, dark mode, locale, process death and reboot.

## 3. Spike completion boundary

This is a documented API/design spike, not a compiled or device-verified spike. No widget or full alarm reliability feature is implemented by this report. Device execution remains blocked until an Android SDK/emulator or physical test device is available.
