# Privacy Policy

Last updated: 2026-12-05

**StarClient** is an unofficial open-source client that connects directly from your Android device to TeamSpeak servers selected by you. The maintainers operate no intermediary server, telemetry pipeline, or backend service.

## Data Handled Locally on Your Device

- **Identity Vault (`starclient_identity`)**: Your TeamSpeak identity is generated locally and encrypted with AES-GCM backed by Android Keystore (`starclient_identity_v1`). Cloud backups of this store are explicitly disabled in `AndroidManifest.xml` (`allowBackup="false"`) and backup rules. You can manually export or import your identity string in Settings.
- **Server Bookmarks (`starclient_servers`)**: Saved servers (name, host, port, nickname, optional password, favorite flag, and last connected timestamp) are stored locally in DataStore Preferences so you can reconnect quickly.
- **App & Audio Settings (`starclient_settings`, `starclient_audio`)**: UI theme, accent color, language preference, single-tap channel join, disconnect confirmation, default mic mode, VAD threshold, floating voice overlay settings (enabled flag, in-app visibility, floating PTT button, opacity), stream quality preset, and per-user local mute/volume settings are stored locally.
- **In-Memory Session Data**: Active chat messages (`MAX_CHAT_HISTORY = 200`), incoming pokes, channel/server group metadata cached for UI/rank management, channel passwords used for reconnection, and live ping metrics exist **only in memory** during an active session and are discarded when the service disconnects or stops.
- **Deep Links (`ts3server://`)**: Incoming `ts3server://` links are parsed locally to populate Quick Connect fields and are never transmitted externally except when you connect to the specified server.
- **Live Audio & Video**: Microphone audio, camera video, and screen/system-audio streams are captured only while explicitly active and transmitted directly to the connected server / WebRTC peers. The app does not record or archive audio, video, or chat logs.

## Data Not Collected

StarClient includes **no analytics, no advertising SDKs, no crash-reporting SDKs, and no project-operated servers**. Maintainers receive no connection details, identities, audio, video, or usage telemetry.

## Permissions

The app requests network access for server connections, microphone (`RECORD_AUDIO`) for voice transmission, camera (`CAMERA`) and `MediaProjection` for optional video/screen sharing, Bluetooth/audio-device routing permissions, notification/foreground-service permissions to keep active calls reliable in the background, and optional `Display over other apps` (`SYSTEM_ALERT_WINDOW`) permission only if you enable the floating voice overlay.

## Deletion

Uninstalling StarClient or clearing its app storage removes all locally stored bookmarks, preferences, and encrypted identity material. Data already sent to a TeamSpeak server or other participants is governed by that server's own policies.

For security vulnerabilities, follow [SECURITY.md](SECURITY.md).
