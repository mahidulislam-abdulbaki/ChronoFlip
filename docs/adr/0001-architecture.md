# ADR 0001: Application architecture and module boundaries

- Status: Accepted for Phase 0
- Date: 2026-12-04
- Scope: ChronoFlip Android application

## Context

Blueprint v2.0 specifies Kotlin, Jetpack Compose + Material 3, MVVM/Clean Architecture, Coroutines + Flow, Room for durable domain records, DataStore for preferences, and platform adapters for AlarmManager, notifications and receivers. Features should depend on core abstractions rather than one another.

## Decision

1. Use Kotlin + Jetpack Compose + Material 3; minSdk 26. Keep the package `com.chronoflip.app` provisional until the project owner confirms a domain-controlled namespace.
2. Use MVVM at the UI boundary: Compose screen -> ViewModel/StateFlow -> repository interface -> implementation. ViewModels must not call Android system services directly.
3. Planned modules are `app`, `core:designsystem`, `core:database`, `core:datastore`, `core:time`, `core:notifications`, `core:platform`, and `feature:*` as enumerated in Blueprint v2.0 §6.1.
4. The starter currently remains a single `:app` Gradle module. `core/` and `feature/` are documentation placeholders, not compiled Gradle modules. Extract modules only when interfaces and tests can move with them; do not create empty modules merely to simulate completion.
5. Use Room for alarms, timer records, laps and focus history; DataStore for user preferences. Use IANA `ZoneId` for world clock. Use absolute `endAtEpochMs` for running timers.
6. Keep network dependencies and `INTERNET` permission out of the MVP. Add network only through a separate, opt-in P2 design and ADR.

## Consequences

- A modular target is documented, but module extraction is explicitly not complete in this starter.
- Architecture tests and implementation boundaries must be added as the corresponding features are implemented.
- `com.chronoflip.app` is not proof of trademark, domain or package ownership.

## Rejected alternatives

- Copying a reference app's package, code or assets: rejected for provenance and licensing reasons.
- ViewModels calling AlarmManager/Room directly: rejected because it couples UI state to platform APIs and makes testing harder.
