# Phase 3 provider and privacy decisions

## Weather provider

Open-Meteo has a no-key JSON API and requires visible attribution for CC BY 4.0 weather data. Its public free API is for non-commercial use; commercial usage requires a commercial plan. The app must not silently enable network weather. Before integration, confirm whether this app is commercial and approve the provider's current terms. Manual city selection is the default; device location is not required.

References reviewed 2026-12-05:
- https://open-meteo.com/en/docs
- https://open-meteo.com/en/pricing
- https://github.com/open-meteo/open-meteo

## Cloud backup / sync

Before a remote provider is integrated, decide:
- Provider and base URL
- Account/authentication and token storage
- Data retention and remote deletion semantics
- Whether backup is user-triggered or scheduled (default must remain off)
- Encryption and recovery model; the current portable archive uses a user passphrase and cannot be recovered if it is lost
- Conflict and tombstone retention policy

No credentials, API keys, endpoints, or accounts are included in the repository.


## Implemented adapters (2026-12-05)

- `OpenMeteoWeatherClient` and a Settings panel now support user-entered coordinates, explicit opt-in, on-demand current weather and attribution. Keep the feature disabled for commercial distribution unless an appropriate Open-Meteo commercial plan/permission is in place.
- `SupabaseBackupGateway` and `supabase/migrations/202612050001_user_backups.sql` provide encrypted snapshot transport and user-row isolation. A Supabase project, public anon key, Supabase Auth sign-in/token refresh, and restore UX are still required. Never embed a service-role key.
- The Supabase adapter is not multi-device record sync. It stores a single encrypted backup snapshot per authenticated user.
