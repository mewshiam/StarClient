# Contributing to StarClient

Thanks for helping improve **StarClient**! Because StarClient handles real-time audio, WebRTC video, and encrypted identities, contributions should preserve connection stability, bounded audio latency, full RTL compatibility, and strict user control over microphone and camera transmission.

## Before Opening a Change

- Search existing issues and pull requests first.
- Open an issue before major behavioral or architectural changes.
- **Never** commit server passwords, identity files, real server addresses, participant data, `local.properties`, APKs, keystores, or signing keys.
- Keep user-visible strings out of Kotlin code—add them to `app/src/main/res/values/strings.xml` and update `values-fa/strings.xml` and all supported locales (see [Localization & RTL Guide](docs/LOCALIZATION_AND_RTL.md)).
- Follow RTL layout rules (`Start`/`End` alignment, `Icons.AutoMirrored.*`, `LtrText` for hosts/ports/UIDs).

## Verification

See [Building & Releasing](docs/BUILDING.md) for toolchain versions. Before submitting a PR, verify:

```bash
./gradlew :ts6-protocol:test :audio-opus:testDebugUnitTest :audio-opus:lintDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --stacktrace
```

Changes to native audio or WebRTC device interaction should also be tested on a physical Android device without exposing private server details.

## Pull Requests & Licensing

Explain the user-visible behavior, technical approach, tests performed, and any known limitations. By submitting a contribution, you represent that you have the right to license your contribution under this repository's **[GNU Affero General Public License v3.0](LICENSE)** and that any third-party material is clearly identified with a compatible license.

All contributors must follow [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).
