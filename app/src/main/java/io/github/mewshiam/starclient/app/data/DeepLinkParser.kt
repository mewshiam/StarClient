package io.github.mewshiam.starclient.app.data

import io.github.mewshiam.starclient.protocol.ServerConfig
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

data class ParsedServerLink(
    val config: ServerConfig,
    val channelName: String? = null,
)

object DeepLinkParser {
    fun parse(rawUri: String?, defaultNickname: String = UserPreferences.DEFAULT_NICKNAME): ParsedServerLink? {
        if (rawUri.isNullOrBlank()) return null
        val uri = runCatching { URI(rawUri.trim()) }.getOrNull() ?: return null
        if (!uri.scheme.equals("ts3server", ignoreCase = true)) return null

        val host = uri.host?.trim().orEmpty().ifBlank {
            uri.authority?.substringBefore(':')?.trim().orEmpty()
        }
        if (host.isBlank()) return null

        val queryParams = parseQuery(uri.rawQuery)
        val port = queryParams["port"]?.toIntOrNull()?.takeIf { it in 1..65535 }
            ?: uri.port.takeIf { it in 1..65535 }
            ?: 9987
        val nickname = queryParams["nickname"]?.takeIf { it.trim().length in 3..30 } ?: defaultNickname
        val password = queryParams["password"].orEmpty()
        val channel = queryParams["channel"]?.takeIf { it.isNotBlank() }

        return ParsedServerLink(
            config = ServerConfig(
                host = host,
                port = port,
                nickname = nickname,
                password = password,
            ).normalized(),
            channelName = channel,
        )
    }

    fun buildUri(server: SavedServer): String {
        val builder = StringBuilder("ts3server://${server.host.trim()}")
        val params = mutableListOf<String>()
        if (server.port != null && server.port != 9987) {
            params.add("port=${server.port}")
        }
        if (server.nickname.isNotBlank()) {
            params.add("nickname=${URLEncoder.encode(server.nickname.trim(), "UTF-8")}")
        }
        if (params.isNotEmpty()) {
            builder.append('?').append(params.joinToString("&"))
        }
        return builder.toString()
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = mutableMapOf<String, String>()
        for (pair in rawQuery.split('&')) {
            val idx = pair.indexOf('=')
            if (idx <= 0) continue
            val key = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
            val value = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
            result[key] = value
        }
        return result
    }
}
