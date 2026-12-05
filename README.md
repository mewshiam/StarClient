<div align="center">

<img src="docs/assets/starclient-banner.svg" alt="StarClient Banner" width="100%"/>

<br/><br/>

**English** · [فارسی (Persian)](README.fa.md)

[![Android CI](https://github.com/mewshiam/StarClient/actions/workflows/android.yml/badge.svg)](https://github.com/mewshiam/StarClient/actions/workflows/android.yml)
[![Release](https://img.shields.io/github/v/release/mewshiam/StarClient?display_name=tag&color=4D8AFF)](https://github.com/mewshiam/StarClient/releases)
[![License: AGPL-3.0](https://img.shields.io/badge/License-AGPL--3.0-25DD85.svg)](LICENSE)
[![Android API](https://img.shields.io/badge/Android-API%2026%2B%20(Target%2035)-38BDF8.svg)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10%20%7C%20Compose%20M3-A78BFA.svg)](gradle/libs.versions.toml)

*An open-source Android client for **TeamSpeak 6** combining TeamSpeak 6's sleek dark design identity with Material Design 3, low-latency Opus voice, AI noise suppression, a Discord-style floating voice overlay, WebRTC video/screen sharing, full Settings, and native RTL support.*

</div>

---

> **Disclaimer**: StarClient is an unofficial community project. It is not affiliated with, endorsed by, or sponsored by TeamSpeak Systems GmbH. TeamSpeak and related names and marks are the property of their respective owners.

---

## Features

| Category | Capabilities |
| --- | --- |
| **TeamSpeak 6 Material 3 UI** | Layered **TS6 Dark**, **AMOLED Pure Black**, **Light Slate**, and **Follow System** themes; 5 customizable accent presets; Android 12+ Material You dynamic color; adaptive bottom bar / tablet navigation rail; custom adaptive & Android 13+ monochrome launcher icons. |
| **Voice, VAD & AI Denoising** | **Push-to-Talk** (with optional haptics), **Voice Activity Detection (VAD)** with live mic input level meter & configurable threshold, **Continuous**, and **Muted** modes; **StarClient Clarity** (C++ transient suppressor + `DeepFilterNet` / `RNNoise v0.2` + `VoiceGate`), 48 kHz mono 64 kbps `libopus`, hardware AEC, VoIP Bluetooth/Speaker/Earpiece route switching, and per-user 0–200% gain + local mute. |
| **Floating Voice Overlay** | Optional Discord-style system overlay (`SYSTEM_ALERT_WINDOW`): collapsed draggable bubble pulsing with the active speaker's name, expanded channel participant & quick voice-control card, optional floating PTT button, adjustable opacity, background-only or in-app visibility toggle, and drag-to-dismiss gesture. |
| **Channels, Ranks & Chat** | Searchable hierarchical channel tree with spacer rendering, per-channel **Subscribe / Subscribe All**, "My Channel" jump, password prompts, live UDP speaking rings, **My Profile & Ranks** + **Manage Ranks** (server/channel group add & remove), **Channel / Server / Direct** text chat with unread indicators, **Poke** alerts, Away status & live nickname editing. |
| **Protocol & Connection Reliability** | Optional/no-port domain connections via DNS SRV (`_ts3._udp`) and TSDNS (`_tsdns._tcp`) resolution, TeamSpeak 3/6 & TeaSpeak `Init1` compatibility, 12-second silent-disconnect heartbeat watchdog, real-time RTT ping pill, and `ts3server://` deep-link support. |
| **WebRTC Video & Screen Share** | Broadcast mobile camera (portrait/landscape adaptive + front/rear switch) or device screen with internal system/game audio (Android 10+ `MediaProjection`), quality presets (`480p30` to `1080p30` / `720p60`), viewer approval controls, multi-stream cards, pinch-to-zoom fullscreen, and Picture-in-Picture. |
| **Settings, Identity & Backups** | Full Settings hub; Android Keystore AES-GCM identity generation with export/import/regeneration; server bookmarks with favorites, duplicate, `ts3server://` link copy, and JSON backup import/export; notification quick actions (Mute Mic, Deafen, Stop Stream, Disconnect). |
| **Multi-Language & Full RTL** | First-class **English** and **Persian (فارسی - RTL)** support alongside **Arabic (RTL)**, **German**, **Spanish**, **French**, **Turkish**, and **Russian**, with instant in-app language switching (`AppCompatDelegate`) and BiDi-safe formatting for IPs, ports, and UIDs. |

---

## Download & Install

Grab the latest pre-built ABI-split or `universal` APK (`StarClient-<tag>-<abi>.apk`) from [GitHub Releases](https://github.com/mewshiam/StarClient/releases) or download the latest CI debug artifact from [Android CI](https://github.com/mewshiam/StarClient/actions/workflows/android.yml). Release APKs are signed with a consistent release keystore so updates install cleanly in place.

- **Package ID**: `io.github.mewshiam.starclient`
- **Minimum Android**: Android 8.0 (API 26)
- **Target SDK**: Android 15 (API 35) · **Compile SDK**: 37

---

## Architecture Overview

```mermaid
flowchart TB
    UI["StarClient Compose UI (Material 3 + TS6 Tokens)\nHomeHub · Channels · Chat · Streams · VoiceDock · Settings"]
    Overlay["VoiceOverlayController (SYSTEM_ALERT_WINDOW)\nCollapsed Bubble · Floating PTT · Expanded Card"]
    Svc["TeamSpeakService (Foreground Service)\nNotification Controls · Watchdog · Reconnect · Speaker Tracker"]
    Stores["DataStore & Keystore\nAppPreferences · ServerStore · AudioPreferences · IdentityVault"]
    Proto[":ts6-protocol\nTs3jSessionClient · ServerEndpointResolver · Init1 · Signaling"]
    Audio[":audio-opus\nlibopus · RNNoise · DeepFilterNet · AudioDeviceRouter · VAD"]
    WebRTC["WebRtcManager\nCamera2 · MediaProjection · Multi-Stream"]

    UI <--> Svc
    UI <--> Stores
    Overlay <--> Svc
    Svc --> Proto
    Svc --> Audio
    Svc --> WebRTC
```

### Repository Layout

```text
StarClient/
├── app/                   # Jetpack Compose UI, Foreground Service, Floating Overlay, DataStore, IdentityVault, WebRTC
├── audio-opus/            # Native C++/JNI Opus, RNNoise v0.2, TransientSuppressor, DeepFilterNet, VoIP Audio Routing, VAD
├── ts6-protocol/          # Pure-JVM TeamSpeak protocol facade (Manevolent/ts3j), SRV/TSDNS resolver, Init1, models, channel tree
├── docs/                  # Architecture, Audio/WebRTC, Build, Localization/RTL guides & SVG assets
├── scripts/               # Developer diagnostics scripts (ADB + WebRTC log monitor)
├── .github/               # CI/Release workflows, Dependabot, Issue & PR templates
├── CHANGELOG.md           # Versioned release notes consumed by the Release workflow
├── CONTRIBUTING.md        # Contribution & verification guidelines
├── PRIVACY.md             # Local data handling & permissions policy
├── SECURITY.md            # Vulnerability reporting policy
└── THIRD_PARTY_NOTICES.md # Open-source attributions & license texts
```

---

## Documentation

- [Architecture Guide](docs/ARCHITECTURE.md) — Modules, foreground service lifecycle, persistence, and UI breakdown
- [Audio DSP & WebRTC Guide](docs/AUDIO_AND_WEBRTC.md) — `StarClient Clarity` pipeline, VAD telemetry, and TS6 stream signaling
- [Building & Releasing](docs/BUILDING.md) — JDK 17, Android SDK 37, NDK 27, CMake 3.22.1, ABI splits, and CI release signing
- [Localization & RTL Guide](docs/LOCALIZATION_AND_RTL.md) — Per-app locales, RTL layout rules, and adding translations
- [Changelog](CHANGELOG.md) · [Privacy Policy](PRIVACY.md) · [Security Policy](SECURITY.md) · [Contributing](CONTRIBUTING.md)

---

## Origins & Credits

StarClient builds upon the open-source work of:
- [astrum-go/astrum-ts6](https://github.com/astrum-go/astrum-ts6) — Upstream Android TeamSpeak 6 client foundation (AGPL-3.0)
- [monet4070/ts3-mobile](https://github.com/monet4070/ts3-mobile) — Initial Android TeamSpeak 3 mobile architecture (Apache-2.0)
- [Manevolent/ts3j](https://github.com/Manevolent/ts3j) — Java TeamSpeak 3 client protocol implementation (Apache-2.0)
- [Xiph.Org Opus](https://opus-codec.org/) & [RNNoise](https://gitlab.xiph.org/xiph/rnnoise), [DeepFilterNet](https://github.com/Rikorose/DeepFilterNet), and [Stream WebRTC Android](https://github.com/GetStream/webrtc-android)

See [NOTICE](NOTICE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for full details.

---

## License

StarClient is licensed under the **[GNU Affero General Public License v3.0](LICENSE)**.
