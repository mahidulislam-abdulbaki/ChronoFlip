# Phase 0 environment verification record

- Verification date: 2026-12-04
- Project: ChronoFlip / Blueprint v2.0
- Result: **PARTIAL — build gate blocked by the authoring environment**

## Checks performed in this environment

| Check | Result | Evidence / limitation |
|---|---|---|
| Java runtime | PASS | OpenJDK 21 is present; project CI is configured for JDK 17 |
| Android manifest XML parsing | PASS | Parsed with Python `xml.etree.ElementTree` |
| MVP manifest network permission | PASS | No `android.permission.INTERNET` declaration found |
| Phase 0 docs and ADR files | PASS | ADR 0001–0005 and spike/checklist files exist |
| ZIP archive integrity | PASS | `unzip -t` reports no archive errors |
| Gradle build | BLOCKED | `gradle` executable is not installed |
| Gradle Wrapper | BLOCKED | No wrapper scripts/JAR or cached distribution is available |
| Android SDK / platform 35 | BLOCKED | `ANDROID_HOME` is unset and no `android.jar` was found |
| Downloading build tools | BLOCKED | DNS/network access to Gradle and Google Android download hosts failed |
| GitHub Actions execution | NOT VERIFIED | This environment has no configured remote repository or authenticated GitHub run result |
| Physical/emulator spike | NOT VERIFIED | No Android SDK emulator or connected device is available |

## Why Phase 0 cannot be certified yet

Blueprint v2.0 §5 defines Phase 0 completion as a passing build, accepted ADRs and a spike report. The ADRs and desk-spike report are present, but the build cannot be executed without Gradle and the Android SDK. The desk-spike report explicitly does not claim device/API validation. The CI workflow is configured, but a workflow file is not evidence of a successful GitHub Actions run.

No fake Gradle wrapper, fabricated build output, or assumed CI success has been added.

## Required final verification on a machine with Android tooling

Use JDK 17, Gradle 8.9, Android SDK Platform 35 and Build Tools 35.0.0. From the repository root:

```bash
gradle wrapper --gradle-version 8.9 --distribution-type bin
./gradlew --no-daemon testDebugUnitTest
./gradlew --no-daemon lintDebug
./gradlew --no-daemon assembleDebug
```

Commit the generated `gradlew`, `gradlew.bat`, and `gradle/wrapper/` files. Push to GitHub and verify the `Android CI` workflow passes. Run the exact-alarm and widget checks on API 26, 31, 33, 34 and a current Android device/emulator as the spike report describes. Keep the Phase 0 gate closed until these results are recorded.
