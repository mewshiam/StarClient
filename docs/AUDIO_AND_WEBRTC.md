# Audio DSP & TeamSpeak 6 WebRTC Pipeline

## Voice Capture & StarClient Clarity DSP

`OpusMicrophoneCapture` captures **48 kHz mono 16-bit PCM** in 10 ms (480-sample) chunks, pairs two chunks into 20 ms (960-sample) Opus frames, and encodes at **64 kbps constrained VBR fullband (`OPUS_APPLICATION_VOIP`)**.

```mermaid
flowchart LR
    Mic["AudioRecord\n48 kHz Mono PCM"] --> Mix["Optional System Audio Mix\n(Android 10+ MediaProjection)"]
    Mix --> TS["Stage 1: C++ TransientSuppressor\n(Clicks / Keyboard Suppression)"]
    TS --> AI["Stage 2: Neural Denoiser\n(DeepFilterNet or RNNoise v0.2)"]
    AI --> Gate["Stage 3: VoiceGate + VAD Hangover\n(Configurable Threshold)"]
    Gate --> Opus["libopus 1.3.1 Encoder\n20 ms · 64 kbps"]
    Opus --> Net["ts3j UDP Voice"]
```

### Suppression Modes (`SuppressionMode`)

| Mode | Pipeline Behavior |
| --- | --- |
| `STAR_CLARITY` *(Default)* | C++ `TransientSuppressor` -> `DeepFilterNet` (with `RNNoise` fallback) -> adaptive `VoiceGate` expander. |
| `DEEPFILTER` | C++ `TransientSuppressor` -> `DeepFilterNet` -> `VoiceGate`. |
| `RNNOISE` | C++ `TransientSuppressor` -> `RNNoise v0.2` -> `VoiceGate`. |
| `NOISE_SUPPRESSOR` | Android platform `NoiseSuppressor` with `VOICE_COMMUNICATION` audio source. |
| `BOTH` | Android platform `NoiseSuppressor` + `RNNoise v0.2` + `VoiceGate`. |
| `OFF` | Raw microphone PCM (with hardware `AcousticEchoCanceler` when available). |

### Voice Activity Detection (VAD) & Mic Telemetry

- In `MicrophoneMode.VOICE_ACTIVITY`, `OpusMicrophoneCapture` compares `max(normalizedFrameRms, neuralVadProbability)` against `vadThreshold` (`0.05f..0.90f`).
- An 18-frame (~180 ms) hangover timer (`VAD_HANGOVER_FRAMES`) prevents clipping word endings.
- When the VAD gate is closed (and no system audio capture is running), frames are not offered to `ts3j`, so `EncodedVoiceSource.isReady()` returns `false` and the server stops showing the active talking indicator.
- Throttled telemetry (`onInputTelemetry`) drives the live microphone input bar in `VoiceControlDock`.

---

## Playback & Audio Routing

- `OpusAudioPlayer` decodes `OPUS_VOICE` and `OPUS_MUSIC` streams per speaker via `NativeOpusDecoder`, maintains per-speaker jitter buffers with packet-loss concealment (PLC), configures `AudioTrack` with `AudioAttributes.USAGE_VOICE_COMMUNICATION` / `CONTENT_TYPE_SPEECH`, and mixes PCM using `ParticipantGainMixer` (0–200% gain and local mute keyed by TeamSpeak `uniqueIdentifier`).
- `AudioDeviceRouter` tracks `AudioManager` communication devices (`SYSTEM`, `SPEAKER`, `EARPIECE`, `WIRED`, `BLUETOOTH`, `USB`) and automatically falls back when a Bluetooth or wired device disconnects. Whenever the user changes output route, `TeamSpeakService` applies `preferredOutputDevice()` to `OpusAudioPlayer.setPreferredDevice(...)` and `preferredInputDevice()` to `OpusMicrophoneCapture.setPreferredDevice(...)` (clearing cleanly to `null` for `SYSTEM`), ensuring switching away from Bluetooth SCO/LE/A2DP to Speaker or Earpiece takes effect immediately across Android API levels.
- `SpeakerActivityTracker` inspects incoming decoded voice frames with a short hold window so active talkers glow consistently in both `ChannelsTab` and the floating voice overlay even on TeaSpeak or servers that do not toggle talk flags reliably.

---

## TeamSpeak 6 WebRTC Video & Screen Sharing

`Ts3jSessionClient` implements TeamSpeak 6's custom command signaling over the UDP control channel using `Ts3Parameter` (preserving exact trailing `\r\n` on SDP payloads):

| Direction | Command / Event | Purpose |
| --- | --- | --- |
| Outbound | `setupstream` | Registers a local `CAMERA` or `SCREEN` broadcast and resolves the server-assigned stream ID. |
| Outbound | `stopstream` | Ends the active local broadcast. |
| Outbound | `joinstreamrequest` | Requests to watch or leave a remote participant's stream. |
| Outbound | `respondjoinstreamrequest` | Accepts (`decision=1` + SDP offer) or rejects (`decision=0`) a viewer request. |
| Outbound | `streamsignaling` | Exchanges ICE candidates and SDP answers (`json` payload). |
| Inbound | `notifystreamstarted` / `stopped` / `updated` | Updates `SessionSnapshot.activeStreams` and participant badges. |
| Inbound | `notifyjoinstreamrequest` / `notifystreamsignaling` | Drives `WebRtcManager` peer connections. |

`WebRtcManager` uses `io.getstream:stream-webrtc-android` with `Camera2Enumerator`, `ScreenCapturerAndroid` (`MediaProjection`), orientation-aware capture format updates, pinch-to-zoom `WebRtcVideoView`, `FullscreenStreamOverlay`, and Android Picture-in-Picture.
