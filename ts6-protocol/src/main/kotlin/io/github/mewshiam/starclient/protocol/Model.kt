package io.github.mewshiam.starclient.protocol

import java.util.UUID

data class ServerConfig(
    val host: String,
    val port: Int? = 9987,
    val nickname: String,
    val password: String = "",
    val displayName: String = "",
) {
    fun normalized(): ServerConfig = copy(
        host = host.trim(),
        nickname = nickname.trim(),
        displayName = displayName.trim(),
    )

    fun validationError(): String? = when {
        host.trim().isEmpty() -> "Server address is required"
        port != null && port !in 1..65535 -> "Port must be between 1 and 65535"
        nickname.trim().length !in 3..30 -> "Nickname must contain 3 to 30 characters"
        else -> null
    }
}

enum class ConnectionPhase {
    DISCONNECTED,
    CONNECTING,
    RECONNECTING,
    CONNECTED,
    DISCONNECTING,
    ERROR,
}

data class ConnectionStatus(
    val phase: ConnectionPhase = ConnectionPhase.DISCONNECTED,
    val detail: String? = null,
    val retryable: Boolean = false,
)

data class ConnectionDiagnostics(
    val pingMs: Int = -1,
    val packetLossPercent: Float = 0f,
)

data class Ts3Channel(
    val id: Int,
    val parentId: Int,
    val orderAfterId: Int,
    val name: String,
    val clientCount: Int,
    val hasPassword: Boolean,
    val isDefault: Boolean,
    val isSubscribed: Boolean = false,
    val neededTalkPower: Int = 0,
    val topic: String = "",
)

enum class StreamType(val value: Int) {
    UNKNOWN(0),
    CAMERA(1),
    SCREEN(2),
    WINDOW(3);

    companion object {
        fun fromValue(value: String?, name: String? = null): StreamType {
            val n = name?.lowercase()?.trim().orEmpty()
            if (n.contains("screen") ||
                n.contains("tela") ||
                n.contains("display") ||
                n.contains("monitor") ||
                n.contains("desktop")
            ) {
                return SCREEN
            }
            if (n.contains("window") ||
                n.contains("janela") ||
                n.contains("devtools") ||
                n.contains("chrome") ||
                n.contains("edge") ||
                n.contains("firefox") ||
                n.contains("discord") ||
                n.contains("app")
            ) {
                return WINDOW
            }
            if (n.contains("cam") ||
                n.contains("camera") ||
                n.contains("câmera") ||
                n.contains("webcam") ||
                n.contains("droidcam") ||
                n.contains("iriun") ||
                n.contains("obs")
            ) {
                return CAMERA
            }

            return when (value?.lowercase()?.trim()) {
                "3", "window", "janela", "app" -> WINDOW
                "2", "screen", "screens", "desktop" -> SCREEN
                "1", "camera", "cameras", "cam", "webcam" -> CAMERA
                else -> if (n.isNotEmpty()) WINDOW else CAMERA
            }
        }
    }
}

enum class StreamPreset(
    val title: String,
    val maxDimension: Int,
    val fps: Int,
    val bitrateKbps: Int,
) {
    BALANCED_720P_30("720p @ 30fps", 720, 30, 2000),
    HIGH_1080P_30("1080p @ 30fps", 1080, 30, 3500),
    GAMING_720P_60("720p @ 60fps", 720, 60, 3500),
    LOW_480P_30("480p @ 30fps", 480, 30, 800);

    val bitrateBps: Int get() = bitrateKbps * 1000
}

data class Ts6StreamInfo(
    val streamId: String,
    val clientId: Int,
    val type: StreamType,
    val width: Int = 1280,
    val height: Int = 720,
    val fps: Int = 30,
    val bitrate: Int = 0,
    val description: String = "",
) {
    val isScreenOrWindow: Boolean get() = type == StreamType.SCREEN || type == StreamType.WINDOW
    val isCamera: Boolean get() = type == StreamType.CAMERA

    fun displayTitle(): String = when {
        description.isNotBlank() -> description
        type == StreamType.SCREEN -> "Screen"
        type == StreamType.WINDOW -> "Window"
        type == StreamType.CAMERA -> "Camera"
        else -> "Stream"
    }
}

data class Ts6StreamSignaling(
    val streamId: String,
    val senderClientId: Int,
    val payload: String,
)

enum class ChatTarget {
    SERVER,
    CHANNEL,
    PRIVATE,
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val target: ChatTarget,
    val targetId: Int = 0,
    val senderId: Int,
    val senderName: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val isOwn: Boolean = false,
)

data class PokeNotification(
    val id: String = UUID.randomUUID().toString(),
    val senderId: Int,
    val senderName: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class Ts3Group(
    val id: Int,
    val name: String,
    val sortId: Int = 0,
    val nameMode: Int = 0,
    val iconId: Long = 0L,
    val type: Int = 1,
)

data class Ts3Participant(
    val id: Int,
    val channelId: Int,
    val nickname: String,
    val isTalking: Boolean,
    val isInputMuted: Boolean,
    val isOutputMuted: Boolean,
    val uniqueIdentifier: String = "",
    val isAway: Boolean = false,
    val awayMessage: String = "",
    val hasActiveCamera: Boolean = false,
    val hasActiveScreen: Boolean = false,
    val hasActiveStream: Boolean = false,
    val serverGroupIds: List<Int> = emptyList(),
    val channelGroupId: Int = 0,
    val databaseId: Int = 0,
    val talkPower: Int = 0,
    val isPrioritySpeaker: Boolean = false,
    val isChannelCommander: Boolean = false,
    val countryCode: String = "",
    val description: String = "",
    val platform: String = "",
    val version: String = "",
    val totalConnections: Int = 0,
)

data class SessionSnapshot(
    val channels: List<Ts3Channel> = emptyList(),
    val participants: List<Ts3Participant> = emptyList(),
    val ownClientId: Int? = null,
    val activeStreams: List<Ts6StreamInfo> = emptyList(),
    val serverGroups: Map<Int, Ts3Group> = emptyMap(),
    val channelGroups: Map<Int, Ts3Group> = emptyMap(),
    val subscribedChannelIds: Set<Int> = emptySet(),
    val serverName: String = "",
) {
    val currentChannelId: Int?
        get() = participants.firstOrNull { it.id == ownClientId }?.channelId

    companion object {
        val Empty = SessionSnapshot()
    }
}

data class ChannelRow(
    val channel: Ts3Channel,
    val depth: Int,
)
