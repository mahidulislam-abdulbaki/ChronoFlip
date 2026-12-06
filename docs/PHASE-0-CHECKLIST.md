# Phase 0 completion checklist

Blueprint v2.0 Phase 0 requires a passing build, accepted ADRs, and a spike report. A configured workflow or a valid ZIP archive is not a substitute for a successful Android build.

| Requirement | Artifact / evidence | Status |
|---|---|---|
| Repository structure and community baseline | `.github/`, root docs, `.gitignore` | Prepared locally; remote GitHub repository not created/verified |
| Namespace | `com.chronoflip.app` in Gradle | Configured provisionally; domain/trademark ownership not verified |
| License decision ADR | `docs/adr/0005-license.md` | Accepted; automated dependency/asset license scan still pending |
| Architecture ADR | `docs/adr/0001-architecture.md` | Accepted |
| Privacy ADR and draft | `docs/adr/0002-privacy-and-network.md`, `PRIVACY.md` | Engineering policy drafted; legal review and final data-flow verification pending |
| DI ADR | `docs/adr/0003-di.md` | Accepted: manual DI for starter |
| Design tokens ADR | `docs/adr/0004-design-tokens.md`, `docs/architecture/design-tokens.md` | Seed documented; token module and visual/accessibility validation pending |
| Exact alarm and widget API spike | `docs/spikes/phase-0-spike-report.md` | Desk spike documented; Android device/API validation pending |
| CI skeleton | `.github/workflows/android.yml` | Configured; remote GitHub Actions run not observed |
| Static project checks | Environment verification record | Manifest XML parses; MVP manifest has no INTERNET permission; ZIP integrity passes |
| Gradle Wrapper | `gradlew`, `gradlew.bat`, `gradle/wrapper/` | BLOCKED: no Gradle distribution or wrapper JAR available locally; download DNS failed |
| Android build | `testDebugUnitTest`, `lintDebug`, `assembleDebug` | BLOCKED: no Gradle executable or Android SDK/platform 35 available |
| Device/API spike | API 26/31/33/34/current device tests | NOT VERIFIED: no emulator or physical test device |

## Current gate

**Phase 0 is NOT COMPLETE and Phase 1 must not start.** The remaining hard gates are: generate and commit the official Gradle 8.9 wrapper; run tests, lint and debug assembly with Android SDK Platform 35; obtain a successful GitHub Actions run; and record device/API results for the alarm/widget spike.

See [`PHASE-0-ENVIRONMENT-VERIFICATION.md`](PHASE-0-ENVIRONMENT-VERIFICATION.md) for the exact checks, environment blockers and commands required to finish verification.
