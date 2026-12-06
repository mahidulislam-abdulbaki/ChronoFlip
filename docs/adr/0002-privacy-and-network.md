# ADR 0002: Privacy, offline-first and permissions

- Status: Accepted for Phase 0
- Date: 2026-12-04

## Context

Blueprint v2.0 §7 requires no account, advertising, analytics or crash-reporting SDK by default; no `INTERNET` permission in MVP; permissions requested only when the user invokes the related feature and after explaining why.

## Decision

- MVP has no account, ad, analytics, crash-reporting, location or network collection.
- Do not declare `INTERNET`, location, overlay or full-screen-intent permissions in the MVP manifest by default.
- Request `POST_NOTIFICATIONS` on API 33+ at the point the user enables an alarm/notification feature, with an in-context explanation and a graceful denied state.
- Exact alarms must check `AlarmManager.canScheduleExactAlarms()` on supported OS versions, explain the special access, and provide a documented inexact fallback where product requirements permit. Do not silently assume access.
- `RECEIVE_BOOT_COMPLETED`, `TIME_SET`, and `TIMEZONE_CHANGED` receivers are only useful once alarm definitions can be reloaded and rescheduled; a placeholder receiver is not a reliability implementation.
- Weather/location and cloud backup are opt-in P2 capabilities and require separate data-flow, provider, retention and permission review before implementation.
- Backups containing user data must be encrypted or carry a clear security warning and explicit user action.
- No signing key, API key, personal data or keystore password may enter Git or development-agent context.

## Consequences

- `PRIVACY.md` is a development draft, not legal advice or a final Play Data Safety declaration.
- Before release, inspect the final merged manifest, dependency graph, data flows and backup behavior; answer Data Safety from actual behavior.
- This ADR does not claim that all runtime permission UX is implemented in the current prototype.
