package io.github.mewshiam.starclient.protocol

import com.github.manevolent.ts3j.protocol.socket.client.AbstractTeamspeakClientSocket
import org.junit.Assert.assertEquals
import org.junit.Test

class PingDiagnosticsTest {
    @Test
    fun convertsSubSecondRttSamplesToRoundedMilliseconds() {
        assertEquals(1, rawSecondsToPingMs(0.0006))
        assertEquals(24, rawSecondsToPingMs(0.024))
        assertEquals(46, rawSecondsToPingMs(0.0456))
        assertEquals(180, rawSecondsToPingMs(0.18))
        assertEquals(1450, rawSecondsToPingMs(1.45))
        assertEquals(9999, rawSecondsToPingMs(9.999))
    }

    @Test
    fun ignoresTs3jNoSampleSentinelAndInvalidValues() {
        assertEquals(-1, rawSecondsToPingMs(null))
        assertEquals(-1, rawSecondsToPingMs(Double.NaN))
        assertEquals(-1, rawSecondsToPingMs(Double.POSITIVE_INFINITY))
        assertEquals(-1, rawSecondsToPingMs(-0.01))
        assertEquals(-1, rawSecondsToPingMs(AbstractTeamspeakClientSocket.TIMEOUT.toDouble()))
        assertEquals(-1, rawSecondsToPingMs(10.0))
    }
}
