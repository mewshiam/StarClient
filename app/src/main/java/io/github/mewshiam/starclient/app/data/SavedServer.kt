package io.github.mewshiam.starclient.app.data

import io.github.mewshiam.starclient.protocol.ServerConfig
import java.util.UUID

enum class ServerValidationError {
    HOST_REQUIRED,
    INVALID_PORT,
    INVALID_NICKNAME,
}

data class SavedServer(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val host: String = "",
    val port: Int? = 9987,
    val nickname: String = UserPreferences.DEFAULT_NICKNAME,
    val password: String = "",
    val lastConnectedAt: Long = 0L,
    val isFavorite: Boolean = false,
) {
    val displayName: String
        get() = name.trim().ifBlank { host.trim().ifBlank { "TeamSpeak Server" } }

    val hostPortDisplay: String
        get() = if (port == null || port == 9987) host.trim() else "${host.trim()}:$port"

    fun toServerConfig(): ServerConfig {
        return ServerConfig(
            host = host.trim(),
            port = port,
            nickname = nickname.trim().ifBlank { UserPreferences.DEFAULT_NICKNAME },
            password = password,
            displayName = name.trim(),
        ).normalized()
    }

    fun validate(): ServerValidationError? = when {
        host.trim().isEmpty() -> ServerValidationError.HOST_REQUIRED
        port != null && port !in 1..65535 -> ServerValidationError.INVALID_PORT
        nickname.trim().length !in 3..30 -> ServerValidationError.INVALID_NICKNAME
        else -> null
    }

    fun validationError(): String? = when (validate()) {
        ServerValidationError.HOST_REQUIRED -> "Server address is required"
        ServerValidationError.INVALID_PORT -> "Port must be between 1 and 65535"
        ServerValidationError.INVALID_NICKNAME -> "Nickname must contain 3 to 30 characters"
        null -> null
    }
}
