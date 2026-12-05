# StarClient

**StarClient** is a modern, open-source Android client for **TeamSpeak 6**, built with Jetpack Compose and Material Design 3 on the TeamSpeak 6 design identity, powered by [Manevolent/ts3j](https://github.com/Manevolent/ts3j), native `libopus`, `RNNoise`, `DeepFilterNet`, and WebRTC.

> This is an unofficial community project. It is not affiliated with, endorsed by, or sponsored by TeamSpeak Systems GmbH. TeamSpeak and related names and marks are the property of their respective owners.

---

## Features

- **TeamSpeak 6 + Material Design 3 Identity**: Layered TS6 Dark, AMOLED Black, Light Slate, and Material You Dynamic Color themes with 5 customizable accent presets and custom StarClient adaptive/monochrome icons.
- **Complete Connected Workspace**:
  - **Channels**: Hierarchical channel tree with search/filter, "My Channel" jump, password prompts, talking rings, away badges, and participant action sheets (0–200% volume, local mute, DM, poke, UID copy, kick).
  - **Text Chat & Pokes**: Server, Channel, and Direct messaging with unread badges plus poke alerts.
  - **WebRTC Video & Screen Sharing**: Camera broadcasting, screen sharing with internal system audio (Android 10+), viewer approval requests, multi-stream viewing, fullscreen zoom, and Picture-in-Picture.
- **Voice & StarClient Clarity DSP**:
  - Push-to-Talk (with optional haptic feedback), **Voice Activity Detection (VAD)** with configurable threshold and live mic level meter, Continuous, and Mute modes.
  - StarClient Clarity (transient suppression + DeepFilterNet/RNNoise + VoiceGate), audio route switching (Speaker, Earpiece, Bluetooth, Wired, USB), and notification media/mute controls.
- **Settings, Identity & Backups**:
  - Full Settings hub for appearance, audio/VAD, behavior, streaming presets, AES-GCM Keystore identity export/import, and bookmark JSON export/import.
  - `ts3server://` deep-link support.
- **Multi-Language & Full RTL Support**:
  - First-class **English** and **Persian (فارسی - RTL)** support, plus **Arabic (RTL)**, **German**, **Spanish**, **French**, **Turkish**, and **Russian** with per-app language switching.

---

## Origins & Credits

StarClient was built on the open-source foundation of:
- [astrum-go/astrum-ts6](https://github.com/astrum-go/astrum-ts6) (AGPL-3.0)
- [monet4070/ts3-mobile](https://github.com/monet4070/ts3-mobile) (Apache-2.0)
- [Manevolent/ts3j](https://github.com/Manevolent/ts3j) (Apache-2.0)

See [NOTICE](NOTICE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for full attribution.

---

## Build & CI

All builds, unit tests, lint checks, and APK packaging run in GitHub Actions (`.github/workflows/android.yml`) targeting JDK 17, Android SDK 35, NDK `27.0.12077973`, and CMake `3.22.1`.

## License

StarClient is licensed under the [GNU Affero General Public License v3.0](LICENSE).
