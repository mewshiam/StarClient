package io.github.mewshiam.starclient.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepLinkParserTest {
    @Test
    fun parsesStandardTs3ServerLink() {
        val parsed = DeepLinkParser.parse("ts3server://voice.starclient.org?port=9990&nickname=Aria&password=secret")
        assertNotNull(parsed)
        assertEquals("voice.starclient.org", parsed!!.config.host)
        assertEquals(9990, parsed.config.port)
        assertEquals("Aria", parsed.config.nickname)
        assertEquals("secret", parsed.config.password)
    }

    @Test
    fun fallsBackToDefaultPortAndNickname() {
        val parsed = DeepLinkParser.parse("ts3server://ts.example.com")
        assertNotNull(parsed)
        assertEquals("ts.example.com", parsed!!.config.host)
        assertEquals(9987, parsed.config.port)
        assertEquals(UserPreferences.DEFAULT_NICKNAME, parsed.config.nickname)
    }

    @Test
    fun rejectsNonTs3Scheme() {
        assertNull(DeepLinkParser.parse("https://example.com"))
        assertNull(DeepLinkParser.parse(""))
        assertNull(DeepLinkParser.parse(null))
    }

    @Test
    fun buildsRoundTripUri() {
        val server = SavedServer(
            host = "voice.example.com",
            port = 10011,
            nickname = "StarUser",
        )
        val uri = DeepLinkParser.buildUri(server)
        assertTrue(uri.startsWith("ts3server://voice.example.com"))
        val parsed = DeepLinkParser.parse(uri)
        assertNotNull(parsed)
        assertEquals("voice.example.com", parsed!!.config.host)
        assertEquals(10011, parsed.config.port)
        assertEquals("StarUser", parsed.config.nickname)
    }
}
