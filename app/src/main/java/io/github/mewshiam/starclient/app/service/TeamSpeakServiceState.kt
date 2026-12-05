package io.github.mewshiam.starclient.app.service

import io.github.mewshiam.starclient.audio.opus.AudioRoutingState
import io.github.mewshiam.starclient.audio.opus.SuppressionMode
import io.github.mewshiam.starclient.protocol.ChatMessage
import io.github.mewshiam.starclient.protocol.ConnectionDiagnostics
import io.github.mewshiam.starclient.protocol.ConnectionStatus
import io.github.mewshiam.starclient.protocol.PokeNotification
import io.github.mewshiam.starclient.protocol.SessionSnapshot
import io.github.mewshiam.starclient.protocol.StreamPreset
import io.github.mewshiam.starclient.protocol.StreamType
import io.github.mewshiam.starclient.protocol.Ts3Participant

enum class MicrophoneMode {
    OFF,
    PUSH_TO_TALK,
    VOICE_ACTIVITY,
    CONTINUOUS,
}

data class WatchedStream(
    val streamId: String,
    val clientId: Int,
    val nickname: String = "",
    val type: StreamType = StreamType.CAMERA,
    val name: String = "",
) {
    val isScreenOrWindow: Boolean get() = type == StreamType.SCREEN || type == StreamType.WINDOW
}

data class ParticipantAudioSettings(
    val volumePercent: Int = 100,
    val muted: Boolean = false,
) {
    val gain: Float
        get() = if (muted) 0f else volumePercent.coerceIn(0, 200) / 100f
}

internal fun Ts3Participant.audioControlKey(): String =
    uniqueIdentifier.ifBlank { "session:$id" }

data class StreamViewer(
    val clientId: Int,
    val nickname: String,
    val streamId: String,
)

data class TeamSpeakServiceState(
    val status: ConnectionStatus = ConnectionStatus(),
    val snapshot: SessionSnapshot = SessionSnapshot.Empty,
    val serverLabel: String? = null,
    val identityReady: Boolean = false,
    val playbackMuted: Boolean = false,
    val participantAudioSettings: Map<String, ParticipantAudioSettings> = emptyMap(),
    val microphoneMode: MicrophoneMode = MicrophoneMode.PUSH_TO_TALK,
    val suppressionMode: SuppressionMode = AudioPreferences.DEFAULT_SUPPRESSION_MODE,
    val isTransmitting: Boolean = false,
    val micInputLevel: Float = 0f,
    val isVadGateOpen: Boolean = false,
    val vadThreshold: Float = 0.35f,
    val microphoneError: String? = null,
    val switchingChannelId: Int? = null,
    val channelError: String? = null,
    val audioRouting: AudioRoutingState = AudioRoutingState.Default,
    val diagnostics: ConnectionDiagnostics = ConnectionDiagnostics(),
    val isAway: Boolean = false,
    val awayMessage: String = "",
    val chatMessages: List<ChatMessage> = emptyList(),
    val unreadServerChat: Int = 0,
    val unreadChannelChat: Int = 0,
    val unreadPrivatePeers: Map<Int, Int> = emptyMap(),
    val pendingPokes: List<PokeNotification> = emptyList(),
    val isBroadcastingCamera: Boolean = false,
    val isBroadcastingScreen: Boolean = false,
    val isFrontCamera: Boolean = true,
    val currentStreamPreset: StreamPreset = StreamPreset.BALANCED_720P_30,
    val isSharingSystemAudio: Boolean = false,
    val activeBroadcastStreamId: String? = null,
    val watchingStreamId: String? = null,
    val watchingStreamClientId: Int? = null,
    val watchingStreams: List<WatchedStream> = emptyList(),
    val autoAcceptStreamViewers: Boolean = true,
    val pendingViewerRequests: List<StreamViewer> = emptyList(),
    val activeViewers: List<StreamViewer> = emptyList(),
) {
    val totalUnreadChat: Int
        get() = unreadServerChat + unreadChannelChat + unreadPrivatePeers.values.sum()
}
