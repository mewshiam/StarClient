# Building & Releasing StarClient

## Toolchain Requirements

- **JDK**: 17 (Temurin recommended; matches CI)
- **Android SDK**: Platform 37 (`platforms;android-37.0`)
- **Android Build Tools**: `37.0.0`
- **Android NDK**: `27.0.12077973` (required to compile `audio-opus` C/C++ sources)
- **CMake**: `3.22.1`
- **Gradle**: Wrapper included (`./gradlew` / `gradlew.bat`, Gradle 9.3.1)

---

## Local Build

1. Create an untracked `local.properties` at the repository root pointing to your Android SDK:
   ```properties
   sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
   ```
   *(On Linux/macOS: `sdk.dir=/path/to/Android/Sdk`)*

2. Run the full verification suite (JVM tests, Android unit tests, Lint, and Debug APK assembly):
   ```bash
   ./gradlew :ts6-protocol:test :audio-opus:testDebugUnitTest :audio-opus:lintDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --stacktrace
   ```
   On Windows PowerShell:
   ```powershell
   .\gradlew.bat :ts6-protocol:test :audio-opus:testDebugUnitTest :audio-opus:lintDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --stacktrace
   ```

3. Output APK paths (ABI-split + universal):
   - `app/build/outputs/apk/debug/app-arm64-v8a-debug.apk`
   - `app/build/outputs/apk/debug/app-armeabi-v7a-debug.apk`
   - `app/build/outputs/apk/debug/app-x86_64-debug.apk`
   - `app/build/outputs/apk/debug/app-x86-debug.apk`
   - `app/build/outputs/apk/debug/app-universal-debug.apk`

4. Optional physical-device native audio/codec instrumentation tests:
   ```bash
   ./gradlew :audio-opus:connectedDebugAndroidTest
   ```

---

## GitHub Actions CI & Releases

- **Continuous Integration (`.github/workflows/android.yml`)**: Runs on every push and PR to `main`, executing unit tests, lint checks, and `assembleDebug`, and uploads `starclient-debug`.
- **Automated Releases (`.github/workflows/release.yml`)**: Triggered on tags matching `v*` (e.g., `v1.0.7`) or manually via `workflow_dispatch`.
  - **Required Production Release Signing in CI**: Configure repository secrets `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD`. The release workflow verifies `RELEASE_KEYSTORE_BASE64` is present and refuses to publish a release signed with an ephemeral debug keystore so app updates install cleanly in place. *(For local developer builds without a keystore, `app/build.gradle.kts` retains a debug-signing fallback for `:app:assembleRelease`.)*
  - **Published Assets & Changelogs**: Produces ABI-split and universal APKs named `StarClient-<tag>-arm64-v8a.apk`, `StarClient-<tag>-armeabi-v7a.apk`, `StarClient-<tag>-x86_64.apk`, `StarClient-<tag>-x86.apk`, and `StarClient-<tag>-universal.apk`, verifies `apksigner` certificates, and automatically extracts that version's release notes from [CHANGELOG.md](../CHANGELOG.md) alongside the signer SHA-256 digest.
