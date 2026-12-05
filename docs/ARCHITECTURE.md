# StarClient Architecture

StarClient is structured as a three-module Gradle project targeting Android (API 26–35) with Jetpack Compose, Material Design 3, and native C++/JNI audio processing.

## Module Graph

```mermaid
flowchart LR
    App[":app\nCompose UI · Service · DataStore · WebRTC"]
    Audio[":audio-opus\nJNI libopus · RNNoise · DeepFilter · VAD"]
    Proto[":ts6-protocol\nJVM ts3j Facade · Models · Stream Signaling"]

    App --> Audio
    App --> Proto
    Audio --> Proto
```

| Module | Package Root | Responsibility |
| --- | --- | --- |
| `:ts6-protocol` | `io.github.mewshiam.starclient.protocol` | Pure-JVM TeamSpeak protocol layer wrapping `Manevolent/ts3j` (`Ts3jSessionClient`, `SessionSnapshotStore`, `ChannelTree`, `Ts3IdentityCodec`, `Model.kt`). |
| `:audio-opus` | `io.github.mewshiam.starclient.audio.opus` | Native JNI `libopus` 1.3.1 encoder/decoder, `RNNoise` v0.2, C++ `TransientSuppressor`, `DeepFilterNet`, `VoiceGate` expander, `OpusMicrophoneCapture` (with VAD + telemetry), `OpusAudioPlayer`, `SystemAudioCapture`, and `AudioDeviceRouter`. |
| `:app` | `io.github.mewshiam.starclient.app` | Android foreground service (`TeamSpeakService`), `MainActivity` (`AppCompatActivity` + SplashScreen + PiP + `ts3server://` deep links), `MainViewModel`, `AppPreferences`, `ServerStore`, `IdentityVault`, `WebRtcManager`, and modular Material 3 Compose UI (`StarClientRoot`). |

---

## Foreground Service & State Flow

`TeamSpeakService` owns the active `Ts3SessionClient`, audio capture/playback engines, `WebRtcManager`, and network-aware reconnection loop (`ReconnectPolicy`):

1. **Unidirectional State**: The service exposes a `StateFlow<TeamSpeakServiceState>` via `TeamSpeakService.SessionBinder`. `MainActivity` collects this state lifecycle-aware and forwards user actions back into `SessionBinder`.
2. **Dynamic Foreground Types**: `startForegroundWithTypes` requests `DATA_SYNC | MEDIA_PLAYBACK`, adding `MICROPHONE`, `CAMERA`, or `MEDIA_PROJECTION` only while the corresponding capture is active.
3. **Notification Controls**: Connected notifications expose quick actions (`ACTION_TOGGLE_MUTE`, `ACTION_TOGGLE_DEAFEN`, `ACTION_STOP_BROADCAST`, `ACTION_DISCONNECT`) alongside online user count.
4. **Diagnostics & Chat**: While `ConnectionPhase.CONNECTED`, a coroutine samples RTT ping (`Ts3jSessionClient.sampleDiagnostics()`), incoming `TextMessageEvent` messages populate a 200-item in-memory ring buffer with per-target unread counters, and `ClientPokeEvent` pushes alert banners into `pendingPokes`.

---

## Persistence & Security

| Store | DataStore Name | Contents | Protection |
| --- | --- | --- | --- |
| `IdentityVault` | `starclient_identity` | Generated/imported TeamSpeak identity material | Encrypted with AES-GCM via Android Keystore (`starclient_identity_v1`); excluded from cloud backup (`xml/backup_rules.xml`). |
| `ServerStore` | `starclient_servers` | Saved server bookmarks, favorites, last connected timestamp | Local DataStore Preferences JSON (`SavedServerSerializer`). |
| `AppPreferences` | `starclient_settings` | Theme mode, accent preset, dynamic color, compact channels, default nickname, mic mode, VAD threshold, haptics, stream preset | Local DataStore Preferences. |
| `AudioPreferences` | `starclient_audio` | Noise suppression mode (`STAR_CLARITY` default, migrates legacy `ASTRUM_CLARITY`) | Local DataStore Preferences with atomic `SuppressionModePreferenceSnapshot` coordinator. |

---

## Modular Compose UI (`app/ui/`)

- `ui/theme/`: `StarClientTheme`, `Tokens.kt` (`AppThemeMode`, `AccentPreset`, `StarExtendedColors`, `LocalStarColors`).
- `ui/StarClientRoot.kt`: Top-level router switching between `HomeHubScreen`, `ConnectedWorkspaceScreen`, `FullscreenStreamOverlay`, and Picture-in-Picture rendering.
- `ui/home/HomeHubScreen.kt`: Adaptive `NavigationBar` (phones) / `NavigationRail` (tablets/landscape) for **Servers**, **Quick Connect**, and **Settings**.
- `ui/workspace/`:
  - `ConnectedWorkspaceScreen.kt`: Top status bar (host, ping pill, online count, Away, Nickname, Settings, Disconnect) + 3-tab `HorizontalPager`.
  - `ChannelsTab.kt`: Searchable channel tree, "My Channel" jump, password prompt, talking-ring avatars, and `ParticipantActionSheet`.
  - `ChatTab.kt`: Channel / Server / Direct messaging with unread badges.
  - `StreamsTab.kt`: Camera & Screen share cards, viewer request approvals, and multi-stream player cards.
  - `VoiceControlDock.kt`: Persistent bottom voice bar with PTT/VAD/Continuous/Off controls, live mic meter, deafen toggle, audio output selector, and StarClient Clarity drawer.
- `ui/settings/SettingsScreen.kt`: Complete settings hub including in-app language picker, identity/bookmark export & import, and open-source credits.
