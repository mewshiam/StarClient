package io.github.mewshiam.starclient.protocol

import com.github.manevolent.ts3j.command.CommandException
import com.github.manevolent.ts3j.command.CommandProcessException
import com.github.manevolent.ts3j.protocol.client.ClientConnectionState
import org.bouncycastle.crypto.InvalidCipherTextException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketException
import java.net.UnknownHostException
import java.util.concurrent.TimeoutException

class ConnectionFailureTest {
    @Test
    fun networkFailuresAreRetryableThroughWrappedCauses() {
        assertTrue(IOException("offline").isRetryableConnectionFailure())
        assertTrue(SocketException("reset").isRetryableConnectionFailure())
        assertTrue(UnknownHostException("host").isRetryableConnectionFailure())
        assertTrue(IllegalStateException(TimeoutException("slow")).isRetryableConnectionFailure())
        assertTrue(RuntimeException(InterruptedException("handshake interrupted")).isRetryableConnectionFailure())
    }

    @Test
    fun protocolAndConfigurationFailuresAreTerminal() {
        assertFalse(CommandException("invalid password", 520).isRetryableConnectionFailure())
        assertFalse(CommandProcessException("nickname is already in use").isRetryableConnectionFailure())
        assertFalse(IllegalArgumentException("bad port").isRetryableConnectionFailure())
    }

    @Test
    fun staleCloneRejectionIsRetryableAfterAConnectionDrop() {
        assertTrue(
            CommandProcessException("too many clones already connected")
                .isRetryableConnectionFailure(),
        )
    }

    @Test
    fun transientHandshakeAckDecryptErrorsAreIgnoredBeforeConnected() {
        val ackDecryptErr = Exception(
            "Problem reading ACK",
            IOException("failed to decrypt ACK", InvalidCipherTextException("mac check in EAX failed")),
        )
        assertTrue(isTransientHandshakeDecryptError(ackDecryptErr, ClientConnectionState.CONNECTING))
        assertTrue(isTransientHandshakeDecryptError(ackDecryptErr, ClientConnectionState.RETRIEVING_DATA))
        assertFalse(isTransientHandshakeDecryptError(ackDecryptErr, ClientConnectionState.CONNECTED))
        assertFalse(
            isTransientHandshakeDecryptError(
                SecurityException("invalid proof signature"),
                ClientConnectionState.CONNECTING,
            ),
        )
    }
}
