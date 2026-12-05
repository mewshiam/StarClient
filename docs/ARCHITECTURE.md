# StarClient Architecture

StarClient is structured as a three-module Gradle project targeting Android (minSdk 26, targetSdk 35, compileSdk 37) with Jetpack Compose, Material Design 3, and native C++/JNI audio processing.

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
| `:ts6-protocol` | `io.github.mewshiam.starclient.protocol` | Pure-JVM TeamSpeak protocol layer wrapping `Manevolent/ts3j` (`Ts3jSessionClient`, `ServerEndpointResolver` for `_ts3._udp` SRV / `_tsdns._tcp`, `Init1ConnectingHandler` for TeaSpeak compatibility, `SessionSnapshotStore`, `ChannelTree`, `ChannelSpacer`, `Ts3IdentityCodec`, `Model.kt`). |
| `:audio-opus` | `io.github.mewshiam.starclient.audio.opus` | Native JNI `libopus` 1.3.1 encoder/decoder, `RNNoise` v0.2, C++ `TransientSuppressor`, `DeepFilterNet`, `VoiceGate` expander, `OpusMicrophoneCapture` (with VAD + telemetry), `OpusAudioPlayer` (VoIP playback + routing), `SystemAudioCapture`, and `AudioDeviceRouter`. |
| `:app` | `io.github.mewshiam.starclient.app` | Android foreground service (`TeamSpeakService` + `SpeakerActivityTracker`), `MainActivity` (`AppCompatActivity` + SplashScreen + PiP + overlay permission/lifecycle + `ts3server://` deep links), `VoiceOverlayController` & `OverlayPolicy`, `MainViewModel`, `AppPreferences`, `ServerStore`, `IdentityVault`, `WebRtcManager`, and modular Material 3 Compose UI (`StarClientRoot`). |

---

## Foreground Service & State Flow

`TeamSpeakService` owns the active `Ts3SessionClient`, audio capture/playback engines, `WebRtcManager`, and network-aware reconnection loop (`ReconnectPolicy`):

1. **Unidirectional State**: The service exposes a `StateFlow<TeamSpeakServiceState>` via `TeamSpeakService.SessionBinder`. `MainActivity` collects this state lifecycle-aware and forwards user actions back into `SessionBinder`.
2. **Dynamic Foreground Types**: `startForegroundWithTypes` requests `DATA_SYNC | MEDIA_PLAYBACK`, adding `MICROPHONE`, `CAMERA`, or `MEDIA_PROJECTION` only while the corresponding capture is active.
3. **Notification Controls & Floating Overlay**: Connected notifications expose quick actions (`ACTION_TOGGLE_MUTE`, `ACTION_TOGGLE_DEAFEN`, `ACTION_STOP_BROADCAST`, `ACTION_DISCONNECT`) alongside online user count. When enabled and granted `SYSTEM_ALERT_WINDOW`, `VoiceOverlayController` renders a `WindowManager` Jetpack Compose overlay governed by `OverlayPolicy` (`shouldShowVoiceOverlay`, edge snapping, bounds clamping, drag-to-dismiss hit testing, and active-speaker ordering).
4. **Diagnostics, Speaker Tracking & Watchdog**: While `ConnectionPhase.CONNECTED`, a 1-second health loop samples RTT ping (`Ts3jSessionClient.sampleDiagnostics()`), inspects `AbstractTeamspeakClientSocket.lastResponse` with a 12-second `HEARTBEAT_TIMEOUT_MS` watchdog to catch silent UDP disconnects, tracks incoming UDP voice packets via `SpeakerActivityTracker`, populates a 200-item chat ring buffer from `TextMessageEvent`, and pushes pokes into `pendingPokes`.
5. **Groups, Ranks & Channel Subscriptions**: `Ts3jSessionClient` loads server/channel groups into `SessionSnapshot`, supports assigning/removing server groups and changing channel groups for both self and other participants, and exposes per-channel subscribe plus `subscribeAllChannels()`.

---

## Persistence & Security

| Store | DataStore Name | Contents | Protection |
| --- | --- | --- | --- |
| `IdentityVault` | `starclient_identity` | Generated/imported TeamSpeak identity material | Encrypted with AES-GCM via Android Keystore (`starclient_identity_v1`); excluded from cloud backup (`xml/backup_rules.xml`). |
| `ServerStore` | `starclient_servers` | Saved server bookmarks, favorites, last connected timestamp | Local DataStore Preferences JSON (`SavedServerSerializer`). |
| `AppPreferences` | `starclient_settings` | Theme mode, accent preset, dynamic color, compact channels, single-tap channel join, disconnect confirmation, keep screen on, default nickname, mic mode, VAD threshold, haptics, stream preset, auto-accept viewers, and floating overlay settings (`voiceOverlayEnabled`, `overlayOnlyInBackground`, `overlayShowPttButton`, `overlayOpacity`) | Local DataStore Preferences. |
| `AudioPreferences` | `starclient_audio` | Noise suppression mode (`STAR_CLARITY` default, migrates legacy `ASTRUM_CLARITY`) | Local DataStore Preferences with atomic `SuppressionModePreferenceSnapshot` coordinator. |

---

## Modular Compose UI (`app/ui/`)

- `overlay/`: `VoiceOverlayController` (Compose-backed `WindowManager` bubble, floating PTT button, expanded channel/voice card, and dismiss zone) and pure-Kotlin `OverlayPolicy` helpers.
- `ui/`:
  - `ui/theme/`: `StarClientTheme`, `Tokens.kt` (`AppThemeMode`, `AccentPreset`, `StarExtendedColors`, `LocalStarColors`).
  - `ui/StarClientRoot.kt`: Top-level router switching between `HomeHubScreen`, `ConnectedWorkspaceScreen`, `FullscreenStreamOverlay`, and Picture-in-Picture rendering.
  - `ui/home/HomeHubScreen.kt`: Adaptive `NavigationBar` (phones) / `NavigationRail` (tablets/landscape) for **Servers**, **Quick Connect** (host with optional port via SRV/TSDNS or `host:port`), and **Settings**, plus disconnect failure banners.
  - `ui/workspace/`:
    - `ConnectedWorkspaceScreen.kt`: Top status bar (host, ping pill, online count, Overlay quick toggle, My Profile & Ranks button, Away, Nickname, Settings, Disconnect) + 3-tab `HorizontalPager`.
    - `ChannelsTab.kt`: Searchable channel tree with `ChannelSpacer` rendering, channel Subscribe / Subscribe All actions, "My Channel" jump, password prompt, talking-ring avatars driven by `activeSpeakerIds`, rank badges, `ParticipantActionSheet`, and `Manage Ranks` sheet.
    - `ChatTab.kt`: Channel / Server / Direct messaging with unread badges.
    - `StreamsTab.kt`: Camera & Screen share cards, viewer request approvals, and multi-stream player cards.
    - `VoiceControlDock.kt`: Persistent bottom voice bar with PTT/VAD/Continuous/Off controls, live mic meter, deafen toggle, audio output selector, and StarClient Clarity drawer.
  - `ui/settings/SettingsScreen.kt`: Complete settings hub including floating voice overlay controls (master toggle, keep visible inside app, floating PTT button, opacity slider), single-tap join / confirm disconnect, in-app language picker, identity/bookmark export & import, and open-source credits.
