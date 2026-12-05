package io.github.mewshiam.starclient.protocol

import org.xbill.DNS.Lookup
import org.xbill.DNS.SRVRecord
import org.xbill.DNS.SimpleResolver
import org.xbill.DNS.Type
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets

data class ResolvedEndpoint(
    val host: String,
    val port: Int,
)

object ServerEndpointResolver {
    const val DEFAULT_TS3_PORT = 9987
    private const val TSDNS_TCP_TIMEOUT_MS = 1500
    private const val DNS_QUERY_TIMEOUT_SEC = 1
    private val FALLBACK_DNS_SERVERS = listOf("1.1.1.1", "8.8.8.8")
    private val IPV4_REGEX = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")

    fun splitHostAndOptionalPort(rawHost: String): Pair<String, Int?> {
        val trimmed = rawHost.trim()
        if (trimmed.isEmpty()) return "" to null

        if (trimmed.startsWith('[')) {
            val closeIdx = trimmed.indexOf(']')
            if (closeIdx > 1) {
                val ip = trimmed.substring(1, closeIdx)
                val suffix = trimmed.substring(closeIdx + 1)
                if (suffix.startsWith(':')) {
                    val parsed = suffix.substring(1).toIntOrNull()?.takeIf { it in 1..65535 }
                    if (parsed != null) return ip to parsed
                }
                return ip to null
            }
        }

        val firstColon = trimmed.indexOf(':')
        val lastColon = trimmed.lastIndexOf(':')
        if (firstColon > 0 && firstColon == lastColon) {
            val parsedPort = trimmed.substring(lastColon + 1).toIntOrNull()?.takeIf { it in 1..65535 }
            if (parsedPort != null) {
                return trimmed.substring(0, lastColon).trim() to parsedPort
            }
        }

        return trimmed to null
    }

    fun isIpLiteral(host: String): Boolean {
        val clean = host.trim().removePrefix("[").removeSuffix("]")
        return IPV4_REGEX.matches(clean) || clean.contains(':')
    }

    fun resolve(
        rawHost: String,
        explicitPort: Int?,
        networkDnsServers: List<String> = emptyList(),
        srvLookup: (serviceDomain: String, dnsServers: List<String>) -> List<ResolvedEndpoint> = ::lookupSrvRecords,
        tsdnsQuery: (tsdnsHost: String, tsdnsPort: Int, targetDomain: String) -> ResolvedEndpoint? = ::queryTsdnsServer,
    ): ResolvedEndpoint {
        val (cleanHost, inlinePort) = splitHostAndOptionalPort(rawHost)
        if (explicitPort != null) {
            return ResolvedEndpoint(cleanHost, explicitPort)
        }
        if (inlinePort != null) {
            return ResolvedEndpoint(cleanHost, inlinePort)
        }
        if (cleanHost.isEmpty() || isIpLiteral(cleanHost)) {
            return ResolvedEndpoint(cleanHost, DEFAULT_TS3_PORT)
        }

        val dnsServers = (networkDnsServers + FALLBACK_DNS_SERVERS)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        // 1. Standard TeamSpeak DNS SRV: _ts3._udp.<domain>
        runCatching { srvLookup("_ts3._udp.$cleanHost", dnsServers).firstOrNull() }
            .getOrNull()
            ?.let { return it }

        // 2. TeamSpeak TSDNS via _tsdns._tcp.<domain> (and parent domain if subdomain)
        val tsdnsCandidates = buildList {
            add(cleanHost)
            val dotIdx = cleanHost.indexOf('.')
            if (dotIdx > 0 && cleanHost.indexOf('.', dotIdx + 1) > dotIdx) {
                add(cleanHost.substring(dotIdx + 1))
            }
        }
        for (candidate in tsdnsCandidates) {
            val tsdnsServers = runCatching { srvLookup("_tsdns._tcp.$candidate", dnsServers) }
                .getOrNull()
                .orEmpty()
            for (tsdns in tsdnsServers) {
                val resolved = runCatching { tsdnsQuery(tsdns.host, tsdns.port, cleanHost) }.getOrNull()
                if (resolved != null) return resolved
            }
        }

        // 3. Fallback to standard TeamSpeak voice port 9987
        return ResolvedEndpoint(cleanHost, DEFAULT_TS3_PORT)
    }

    fun lookupSrvRecords(serviceDomain: String, dnsServers: List<String>): List<ResolvedEndpoint> {
        for (dnsIp in dnsServers) {
            val lookup = runCatching {
                val resolver = SimpleResolver(dnsIp).apply {
                    setTimeout(DNS_QUERY_TIMEOUT_SEC)
                }
                Lookup(serviceDomain, Type.SRV).apply {
                    setResolver(resolver)
                    setCache(null)
                }
            }.getOrNull() ?: continue

            val records = runCatching { lookup.run() }.getOrNull()
            if (!records.isNullOrEmpty()) {
                val parsed = records
                    .filterIsInstance<SRVRecord>()
                    .filter { it.target != null && it.port in 1..65535 }
                    .sortedWith(compareBy<SRVRecord> { it.priority }.thenByDescending { it.weight })
                    .map { srv ->
                        ResolvedEndpoint(
                            host = srv.target.toString(true).trimEnd('.'),
                            port = srv.port,
                        )
                    }
                    .filter { it.host.isNotBlank() }
                if (parsed.isNotEmpty()) return parsed
            }
            if (lookup.result == Lookup.HOST_NOT_FOUND || lookup.result == Lookup.TYPE_NOT_FOUND) {
                return emptyList()
            }
        }
        return emptyList()
    }

    fun queryTsdnsServer(tsdnsHost: String, tsdnsPort: Int, targetDomain: String): ResolvedEndpoint? {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(tsdnsHost, tsdnsPort), TSDNS_TCP_TIMEOUT_MS)
            socket.soTimeout = TSDNS_TCP_TIMEOUT_MS
            val out = socket.getOutputStream()
            out.write("$targetDomain\r\n".toByteArray(StandardCharsets.UTF_8))
            out.flush()
            val response = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
                .readLine()
                ?.trim()
                .orEmpty()
            if (response.isEmpty() || response.equals("404", ignoreCase = true) || response.startsWith("404")) {
                return null
            }
            val (resolvedHost, resolvedPort) = splitHostAndOptionalPort(response)
            if (resolvedHost.isBlank()) return null
            return ResolvedEndpoint(resolvedHost, resolvedPort ?: DEFAULT_TS3_PORT)
        }
    }
}
