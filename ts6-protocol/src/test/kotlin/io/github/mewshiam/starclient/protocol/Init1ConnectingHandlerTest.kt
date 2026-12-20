package io.github.mewshiam.starclient.protocol

import com.github.manevolent.ts3j.command.SingleCommand
import com.github.manevolent.ts3j.command.parameter.CommandSingleParameter
import com.github.manevolent.ts3j.identity.LocalIdentity
import com.github.manevolent.ts3j.protocol.Packet
import com.github.manevolent.ts3j.protocol.ProtocolRole
import com.github.manevolent.ts3j.protocol.client.ClientConnectionState
import com.github.manevolent.ts3j.protocol.packet.PacketBody8Init1
import com.github.manevolent.ts3j.protocol.socket.client.LocalTeamspeakClientSocket
import org.apache.commons.lang.reflect.ConstructorUtils
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.net.InetSocketAddress

class Init1ConnectingHandlerTest {

    @Test
    fun solveInit1PuzzleHandlesSingleByteSolutionsWithoutArrayCopyCrash() {
        val n = ByteArray(64) { 0xFF.toByte() }

        // x = 0 -> solution = 0 (BigInteger.toByteArray() has length 1)
        val zeroX = ByteArray(64)
        val zeroSolution = solveInit1Puzzle(zeroX, n, level = 10)
        assertEquals(64, zeroSolution.size)
        assertArrayEquals(ByteArray(64), zeroSolution)

        // x = 1 -> solution = 1 (BigInteger.toByteArray() has length 1; previously threw src.length=1 srcPos=63)
        val oneX = ByteArray(64).apply { this[63] = 1 }
        val oneSolution = solveInit1Puzzle(oneX, n, level = 100)
        assertEquals(64, oneSolution.size)
        val expectedOne = ByteArray(64).apply { this[63] = 1 }
        assertArrayEquals(expectedOne, oneSolution)
    }

    @Test
    fun encodeUnsigned64BytesPadsShortAndStripsSignByteFor65ByteValues() {
        // 63-byte positive BigInteger (MSB bit 503 = 0, length 63)
        val bytes63 = ByteArray(63) { 0x7F.toByte() }
        val padded63 = encodeUnsigned64Bytes(BigInteger(1, bytes63))
        assertEquals(64, padded63.size)
        assertEquals(0.toByte(), padded63[0])
        assertArrayEquals(bytes63, padded63.copyOfRange(1, 64))

        // 64-byte value with MSB = 0 -> BigInteger.toByteArray() length is 64
        val bytes64NoSign = ByteArray(64) { 0x11 }.apply { this[0] = 0x7A }
        assertArrayEquals(bytes64NoSign, encodeUnsigned64Bytes(BigInteger(1, bytes64NoSign)))

        // 64-byte value with MSB = 1 -> BigInteger.toByteArray() length is 65 (leading 0x00 sign byte)
        val bytes64HighBit = ByteArray(64) { 0xAB.toByte() }
        val bigInt65 = BigInteger(1, bytes64HighBit)
        assertEquals(65, bigInt65.toByteArray().size)
        assertArrayEquals(bytes64HighBit, encodeUnsigned64Bytes(bigInt65))
    }

    @Test
    fun solveInit1PuzzleMatchesModPowForNonTrivialInputs() {
        val x = ByteArray(64) { index -> (index * 7 + 3).toByte() }
        val n = ByteArray(64) { index -> (0x80 + (index % 17)).toByte() }.apply {
            this[63] = (this[63].toInt() or 1).toByte()
        }
        val level = 12
        val actual = solveInit1Puzzle(x, n, level)

        val expectedBigInt = BigInteger(1, x).modPow(BigInteger.valueOf(2L).pow(level), BigInteger(1, n))
        val expected = ByteArray(64)
        val raw = expectedBigInt.toByteArray()
        val srcPos = (raw.size - 64).coerceAtLeast(0)
        val len = raw.size.coerceAtMost(64)
        System.arraycopy(raw, srcPos, expected, 64 - len, len)

        assertArrayEquals(expected, actual)
    }

    @Test(expected = IllegalArgumentException::class)
    fun solveInit1PuzzleRejectsOutOfRangeLevel() {
        solveInit1Puzzle(ByteArray(64), ByteArray(64).apply { this[63] = 1 }, level = -1)
    }

    @Test
    fun socketUsesPatchedConnectingHandlerAndHandlesStep3WithShortSolution() {
        val sentPackets = mutableListOf<PacketBody8Init1>()
        val socket = object : LocalTeamspeakClientSocket() {
            override fun getHandlerClass(state: ClientConnectionState) =
                if (state == ClientConnectionState.CONNECTING) {
                    StarClientHandlerConnecting::class.java
                } else {
                    super.getHandlerClass(state)
                }

            override fun getRemoteSocketAddress(): InetSocketAddress =
                InetSocketAddress("127.0.0.1", 9987)

            override fun writePacket(packet: Packet) {
                val body = packet.body
                if (body is PacketBody8Init1) {
                    sentPackets += body
                }
            }
        }.apply {
            setIdentity(LocalIdentity.generateNew(8))
        }

        // Verify reflective instantiation used by AbstractTeamspeakClientSocket.createHandler
        val handler = ConstructorUtils.invokeConstructor(
            StarClientHandlerConnecting::class.java,
            socket,
        ) as StarClientHandlerConnecting

        // Verify StarTeamspeakClientSocket returns StarClientHandlerConnecting for CONNECTING
        val starSocket = StarTeamspeakClientSocket()
        val method = starSocket.javaClass.getDeclaredMethod("getHandlerClass", ClientConnectionState::class.java)
        method.isAccessible = true
        assertEquals(StarClientHandlerConnecting::class.java, method.invoke(starSocket, ClientConnectionState.CONNECTING))

        val step3 = PacketBody8Init1.Step3().apply {
            x = ByteArray(64).apply { this[63] = 1 }
            n = ByteArray(64).apply { this[0] = 0x7F; this[63] = 0x01 }
            level = 5
            serverStuff = ByteArray(100) { 0x42 }
        }
        val packet = Packet(ProtocolRole.SERVER).apply {
            body = PacketBody8Init1(ProtocolRole.SERVER, step3)
        }

        // Must not throw ArrayIndexOutOfBoundsException
        handler.handlePacket(packet)

        assertEquals(1, sentPackets.size)
        val step4 = sentPackets.single().step
        assertTrue(step4 is PacketBody8Init1.Step4)
        step4 as PacketBody8Init1.Step4
        assertArrayEquals(ByteArray(64).apply { this[63] = 1 }, step4.y)
    }

    @Test
    fun socketCapturesVirtualServerNameFromInitServer() {
        val starSocket = StarTeamspeakClientSocket()
        var capturedName: String? = null
        starSocket.onServerNameReceived = { capturedName = it }

        val initServer = SingleCommand(
            "initserver",
            ProtocolRole.SERVER,
            CommandSingleParameter("aclid", "7"),
            CommandSingleParameter("acn", "Tester"),
            CommandSingleParameter("virtualserver_id", "1"),
            CommandSingleParameter("virtualserver_name", "  Sun Voice Server  "),
        )
        starSocket.process(starSocket, initServer)

        assertEquals("Sun Voice Server", capturedName)
    }
}
