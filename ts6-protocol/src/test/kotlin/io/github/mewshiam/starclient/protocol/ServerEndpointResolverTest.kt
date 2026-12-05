package io.github.mewshiam.starclient.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerEndpointResolverTest {
    @Test
    fun splitsOptionalInlinePortWithoutBreakingIpv6() {
        assertEquals("voice.example.com" to null, ServerEndpointResolver.splitHostAndOptionalPort(" voice.example.com "))
        assertEquals("voice.example.com" to 9990, ServerEndpointResolver.splitHostAndOptionalPort("voice.example.com:9990"))
        assertEquals("2001:db8::1" to 9988, ServerEndpointResolver.splitHostAndOptionalPort("[2001:db8::1]:9988"))
        assertEquals("2001:db8::1" to null, ServerEndpointResolver.splitHostAndOptionalPort("2001:db8::1"))
    }

    @Test
    fun resolvesSrvThenTsdnsThenDefault9987WhenPortIsOmitted() {
        val srvResolved = ServerEndpointResolver.resolve(
            rawHost = "ts.example.com",
            explicitPort = null,
            srvLookup = { domain, _ ->
                if (domain == "_ts3._udp.ts.example.com") {
                    listOf(ResolvedEndpoint("node1.ts.example.com", 10423))
                } else {
                    emptyList()
                }
            },
            tsdnsQuery = { _, _, _ -> error("should not query TSDNS after SRV hit") },
        )
        assertEquals(ResolvedEndpoint("node1.ts.example.com", 10423), srvResolved)

        val tsdnsResolved = ServerEndpointResolver.resolve(
            rawHost = "clan.example.com",
            explicitPort = null,
            srvLookup = { domain, _ ->
                if (domain == "_tsdns._tcp.example.com") {
                    listOf(ResolvedEndpoint("tsdns.example.com", 41144))
                } else {
                    emptyList()
                }
            },
            tsdnsQuery = { host, port, domain ->
                if (host == "tsdns.example.com" && port == 41144 && domain == "clan.example.com") {
                    ResolvedEndpoint("voice2.example.com", 9989)
                } else {
                    null
                }
            },
        )
        assertEquals(ResolvedEndpoint("voice2.example.com", 9989), tsdnsResolved)

        val defaultResolved = ServerEndpointResolver.resolve(
            rawHost = "plain.example.com",
            explicitPort = null,
            srvLookup = { _, _ -> emptyList() },
            tsdnsQuery = { _, _, _ -> null },
        )
        assertEquals(ResolvedEndpoint("plain.example.com", 9987), defaultResolved)
    }

    @Test
    fun explicitPortBypassesDnsSrvAndInlinePort() {
        val resolved = ServerEndpointResolver.resolve(
            rawHost = "voice.example.com",
            explicitPort = 10011,
            srvLookup = { _, _ -> error("should not query SRV with explicit port") },
            tsdnsQuery = { _, _, _ -> error("should not query TSDNS with explicit port") },
        )
        assertEquals(ResolvedEndpoint("voice.example.com", 10011), resolved)
        assertNull(ServerConfig("voice.example.com", null, "Nick").validationError())
    }
}
