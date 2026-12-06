# ADR 0005: Project license

- Status: Accepted for Phase 0
- Date: 2026-12-04

## Context

Blueprint v2.0 §10.2 asks for an explicit license decision and notes Apache-2.0 and GPL-3.0 as candidate project licenses. ChronoFlip is an original implementation; reference projects are research inputs, not code sources.

## Decision

License original ChronoFlip source code under **Apache License 2.0**. Keep the full license text in the repository root. Third-party dependencies and assets retain their own licenses; include notices/attribution where required. Any proposed GPL-licensed dependency or copied code requires a separate compatibility and obligation review before adoption. Bundled fonts must be individually checked (prefer OFL-compatible fonts).

## Consequences

- Apache-2.0 is permissive and includes an express patent grant; contributors grant the license rights described in the license.
- This decision does not grant rights to third-party names, trademarks, fonts, icons or other assets.
- CI dependency/asset license scanning is a required follow-up; it is not yet configured in this starter.
