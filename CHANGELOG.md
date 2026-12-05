# Changelog

All notable changes to **StarClient** are documented in this file.

## [1.0.7] - 2026-12-05

### Added
- **Discord-Style Floating Voice Overlay**: Added a draggable `WindowManager` voice overlay (`VoiceOverlayController` + `OverlayPolicy`) requiring `SYSTEM_ALERT_WINDOW` opt-in from Settings:
  - Collapsed draggable edge-snapping bubble that pulses green and displays the live active speaker pill when anyone talks, plus drag-to-`×` bottom zone dismissal (auto-resetting on the next background transition or toggle).
  - Optional floating Hold-to-Talk (`PTT`) button beside the bubble and inside the expanded card when in Push-to-Talk mode.
  - Expanded floating voice card showing current channel name, live ping/member count, active channel participants with speaking rings, Mute/PTT, Deafen, Audio Output Route switcher, Open App, and Disconnect controls.
  - Overlay Settings card in `SettingsScreen` with **Only When App Is in Background** (off keeps it visible inside StarClient), **Floating PTT Button**, and **Overlay Opacity** slider, plus a quick toggle button in `ConnectedWorkspaceScreen`.

## [1.0.6] - 2026-12-05

### Added
- **Give & Remove Ranks (Self and Others)**: Added `addServerGroupClient`, `removeServerGroupClient`, and `setClientChannelGroup` across `Ts3SessionClient`, `Ts3jSessionClient`, `TeamSpeakService`, and a searchable **Manage Ranks** dialog in participant/profile sheets to assign or remove server groups (`type == 1`) and channel groups for any user including yourself, with live permission error feedback.

### Fixed
- **Rounded Corner Border Clipping in Channels**: Set `shape = RoundedCornerShape(10.dp)` explicitly on channel and speaking-participant `Surface` rows in `ChannelsTab` so the active channel's blue border and speaking highlight border no longer clip against rectangular surface corners.

## [1.0.5] - 2026-12-05

### Changed
- **App Tagline**: Simplified the tagline under StarClient from `"Modern TeamSpeak 6 Client"` to `"TeamSpeak 6 Client"` across all locales.

## [1.0.4] - 2026-12-05

### Fixed
- **Bluetooth Output Route Switching**: Switched `OpusAudioPlayer` from `USAGE_MEDIA` to `USAGE_VOICE_COMMUNICATION` so `AudioManager.setCommunicationDevice(...)` (Android 12+) and `isSpeakerphoneOn` / Bluetooth SCO controls actually reroute incoming voice away from Bluetooth when selecting Speaker, Earpiece, Wired, USB, or System Auto.
- **Explicit Preferred Output & Input Routing**: Removed the Android 12+ bypass in `AudioDeviceRouter.preferredOutputDevice()` / `preferredInputDevice()` so `AudioTrack` and `AudioRecord` explicitly bind to the chosen route (or clear back to `null` for System Auto), surfaced route errors in `VoiceControlDock`, and replaced leftover Portuguese route strings with clean English defaults.

## [1.0.3] - 2026-12-05

### Fixed
- **Empty `[spacer]` Channels Now Joinable**: Fixed `ChannelSpacerRow` skipping click/double-click handlers when a channel had zero participants (`hasChildren == false`), so empty formatted/spacer voice channels (e.g. on `tssv.ir`) can now be tapped or double-tapped to join.
- **Silent Disconnect Detection**: Added a `lastResponse` heartbeat timeout & socket-state monitor in `Ts3jSessionClient` + `TeamSpeakService`, surfaced disconnect reasons on `HomeHubScreen`, and prevented zombie "Connected" sessions when UDP traffic stops or `ts3j` disconnects silently without `DisconnectedEvent`.
- **Live Speaking Indicators**: Wired incoming voice packets (`onVoiceFrame`) and local transmit/VAD state to participant speaking indicators (`activeSpeakerIds`, green avatar ring, highlighted card, and equalizer badge).

### Added
- **Channel Subscribe / Unsubscribe Controls**: Added a Channel Actions sheet (via channel menu button or long-press) with Join + Subscribe/Unsubscribe, a one-tap **Subscribe All** toolbar button, and channel subscription tracking (`ChannelSubscribedEvent` / `ChannelUnsubscribedEvent`).
- **Ranks, Groups & Profile Info**: Parsed `ServerGroupListEvent`, `ChannelGroupListEvent`, `ClientJoinEvent`, and `notifyclientinfo` to show server groups (ranks), channel group, talk power, client/DB ID, country, version/platform, connection count, and description in participant rows, user sheets, and a new **My Profile & Ranks** button in the top bar.

## [1.0.2] - 2026-12-05

### Fixed
- **TeaSpeak Handshake Key-Transition ACK (`Problem reading ACK` / `mac check in EAX failed`)**: Ignored transient `InvalidCipherTextException` decryption noise on pre-`CONNECTED` transition ACKs so servers such as `TeaSpeak 1.5.6` (`tssv.ir`) do not emit a premature `Connection Error` during `clientek` cipher handoff.
- **Fast DNS SRV Fallback**: Stopped retrying fallback DNS servers after an authoritative `HOST_NOT_FOUND` / `TYPE_NOT_FOUND` SRV answer, and reduced per-resolver query timeout to `1s`.

## [1.0.1] - 2026-12-05

### Fixed
- **Init1 Handshake Crash (`src.length=1 srcPos=63 dst.length=64`)**: Replaced `ts3j`'s `LocalClientHandlerConnecting` with `StarClientHandlerConnecting` (`StarTeamspeakClientSocket`) to properly zero-pad short (`< 64`-byte) and strip sign-extended (`65`-byte) BigInteger Init1 Step 3 RSA challenge solutions, and preserve full IP addresses in `clientinitiv`.
- **Live Ping Diagnostics**: Converted `ts3j` ping RTT samples from seconds to milliseconds and read the newest tail `PONG` sample instead of the frozen index-0 entry.
- **Duplicate Sent Chat Messages**: Deduplicated outgoing `notifytextmessage` server echoes against pending optimistic chat bubbles.
- **TeamSpeak Channel Spacers**: Parsed and rendered `[spacer...]`, `[cspacer...]`, `[rspacer...]`, `[*spacer...]`, stacked tags, and combined modifiers like `[*cspacer3h]___`.

### Added
- **Optional / No-Port Servers**: Added `"No port (Auto / SRV)"` support in Quick Connect and Saved Servers with `_ts3._udp` DNS SRV, `_tsdns._tcp` TSDNS, and default port `9987` fallback.
- **ABI-Split + Universal Release APKs & Persistent Signing**: Split APKs for `arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`, plus `universal`, signed with StarClient's persistent release key for seamless in-place updates.

## [1.0.0] - 2026-12-05

### Added
- **Standalone Rebrand (`io.github.mewshiam.starclient`)**: Complete transition to StarClient with custom vector adaptive launcher icon, Android 13+ monochrome themed icon, splash screen, notification silhouette, and SVG brand assets.
- **TeamSpeak 6 Material Design 3 UI**:
  - `TS6 Dark`, `AMOLED Pure Black`, `Light Slate`, and `Follow System` themes with 5 accent presets and Material You dynamic color (Android 12+).
  - Modular Compose architecture (`HomeHubScreen`, `ConnectedWorkspaceScreen`, `ChannelsTab`, `ChatTab`, `StreamsTab`, `VoiceControlDock`, `SettingsScreen`) with adaptive phone bottom bar and tablet navigation rail.
- **Complete Client Features**:
  - **Voice Activity Detection (VAD)** mode with configurable threshold slider, 180 ms hangover gate, and real-time mic input level meter.
  - **Text Chat & Pokes**: Server, Channel, and Direct messaging with unread badges plus poke alerts and reply/poke actions.
  - **Presence & Diagnostics**: Away status + custom message, live nickname editing, real-time RTT ping pill, and channel/server kick actions.
  - **Deep Links & Notification Actions**: `ts3server://` URI parsing/sharing and foreground notification quick actions (Mute Mic, Deafen, Stop Stream, Disconnect).
  - **Settings & Backups**: Dedicated Settings hub with encrypted identity export/import/regeneration and bookmark JSON export/import.
- **Multi-Language & Full RTL Support**: Standardized **English** and **Persian (`fa` - RTL)** alongside **Arabic (`ar` - RTL)**, **German**, **Spanish**, **French**, **Turkish**, and **Russian**, with per-app locale switching and BiDi-safe `LtrText` rendering.

### Changed
- Renamed `SuppressionMode.ASTRUM_CLARITY` to `STAR_CLARITY` with backward-compatible DataStore migration.
- Replaced hardcoded Portuguese UI/service strings with localized string resources across all 8 supported languages.
- Updated repository documentation (`README.md`, `README.fa.md`, `docs/*`, `THIRD_PARTY_NOTICES.md`, `PRIVACY.md`, `CONTRIBUTING.md`) and CI/release workflows.

### Upstream Foundation
- Built upon [`astrum-go/astrum-ts6`](https://github.com/astrum-go/astrum-ts6) (`0.9.0-m8` + WebRTC video/screen sharing + neural denoising), [`monet4070/ts3-mobile`](https://github.com/monet4070/ts3-mobile), and [`Manevolent/ts3j`](https://github.com/Manevolent/ts3j).

[1.0.7]: https://github.com/mewshiam/StarClient/compare/v1.0.6...v1.0.7
[1.0.6]: https://github.com/mewshiam/StarClient/compare/v1.0.5...v1.0.6
[1.0.5]: https://github.com/mewshiam/StarClient/compare/v1.0.4...v1.0.5
[1.0.4]: https://github.com/mewshiam/StarClient/compare/v1.0.3...v1.0.4
[1.0.3]: https://github.com/mewshiam/StarClient/compare/v1.0.2...v1.0.3
[1.0.2]: https://github.com/mewshiam/StarClient/compare/v1.0.1...v1.0.2
[1.0.1]: https://github.com/mewshiam/StarClient/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/mewshiam/StarClient/releases/tag/v1.0.0
