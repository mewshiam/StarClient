package io.github.mewshiam.starclient.protocol

import com.github.manevolent.ts3j.command.SingleCommand
import com.github.manevolent.ts3j.command.parameter.CommandSingleParameter
import com.github.manevolent.ts3j.protocol.Packet
import com.github.manevolent.ts3j.protocol.ProtocolRole
import com.github.manevolent.ts3j.protocol.client.ClientConnectionState
import com.github.manevolent.ts3j.protocol.packet.PacketBody2Command
import com.github.manevolent.ts3j.protocol.packet.PacketBody8Init1
import com.github.manevolent.ts3j.protocol.packet.handler.PacketHandler
import com.github.manevolent.ts3j.protocol.packet.handler.client.LocalClientHandlerConnecting
import com.github.manevolent.ts3j.protocol.socket.client.AbstractTeamspeakClientSocket
import com.github.manevolent.ts3j.protocol.socket.client.LocalTeamspeakClientSocket
import com.github.manevolent.ts3j.util.Ts3Crypt
import com.github.manevolent.ts3j.util.Ts3Debugging
import java.io.IOException
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Random

/**
 * [LocalTeamspeakClientSocket] subclass that uses [StarClientHandlerConnecting] during
 * [ClientConnectionState.CONNECTING] to fix ts3j's Init1 Step 3 array-copy bug when the
 * RSA puzzle solution fits in fewer than 64 bytes.
 */
internal class StarTeamspeakClientSocket : LocalTeamspeakClientSocket() {
    @Volatile
    var onServerNameReceived: ((String) -> Unit)? = null

    override fun process(client: AbstractTeamspeakClientSocket, singleCommand: SingleCommand) {
        if (singleCommand.name.equals("initserver", ignoreCase = true)) {
            val name = singleCommand.get("virtualserver_name")?.value?.trim()
            if (!name.isNullOrEmpty()) {
                onServerNameReceived?.invoke(name)
            }
        }
        super.process(client, singleCommand)
    }

    override fun getHandlerClass(state: ClientConnectionState): Class<out PacketHandler> =
        if (state == ClientConnectionState.CONNECTING) {
            StarClientHandlerConnecting::class.java
        } else {
            super.getHandlerClass(state)
        }
}

/**
 * Replacement for ts3j's [LocalClientHandlerConnecting] whose Init1 Step 3 padding uses
 * `Math.abs(solution.length - 64)` as the source offset, throwing
 * `ArrayIndexOutOfBoundsException` whenever `solution.length < 64` (e.g. `src.length=1 srcPos=63`).
 *
 * Kept public with a public `(LocalTeamspeakClientSocket)` constructor because
 * `AbstractTeamspeakClientSocket.createHandler` instantiates it reflectively via
 * `ConstructorUtils.invokeConstructor`.
 */
class StarClientHandlerConnecting(
    client: LocalTeamspeakClientSocket,
) : LocalClientHandlerConnecting(client) {
    private val random = Random()
    private var randomBytes: ByteArray? = null
    private var alphaBytes: ByteArray? = null

    override fun onAssigned() {
        val packet = PacketBody8Init1(ProtocolRole.CLIENT)
        val step = PacketBody8Init1.Step0()
        val nonce = ByteArray(4).also(random::nextBytes)
        randomBytes = nonce
        step.random = nonce
        step.setTimestamp((System.currentTimeMillis() / 1000L).toInt())
        packet.step = step
        sendInit1(packet)
    }

    override fun handlePacket(packet: Packet) {
        when (val body = packet.body) {
            is PacketBody8Init1 -> handleInit1(body)
            is PacketBody2Command -> handleCommand(body)
        }
    }

    private fun handleInit1(init1: PacketBody8Init1) {
        Ts3Debugging.debug("Handle Init1 step ${init1.step.number}")
        val step: PacketBody8Init1.Step = when (init1.step.number.toInt()) {
            1 -> {
                val reply = init1.step as PacketBody8Init1.Step1
                val expected = randomBytes
                if (expected != null) {
                    for (i in 0 until 4) {
                        if (expected[3 - i] != reply.a0reversed[i]) {
                            Ts3Debugging.debug("[WARNING] random byte mismatch!")
                            break
                        }
                    }
                }
                PacketBody8Init1.Step2().apply {
                    a0reversed = reply.a0reversed
                    serverStuff = reply.serverStuff
                }
            }

            3 -> {
                val reply = init1.step as PacketBody8Init1.Step3
                val y = solveInit1Puzzle(reply.x, reply.n, reply.level)
                PacketBody8Init1.Step4().apply {
                    level = reply.level
                    x = reply.x
                    n = reply.n
                    this.y = y
                    serverStuff = reply.serverStuff
                    setClientIVcommand(createInitIv().build().toByteArray(StandardCharsets.UTF_8))
                }
            }

            127 -> {
                try {
                    Thread.sleep(1000L)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
                onAssigned()
                return
            }

            else -> throw IllegalArgumentException("unexpected Init1 server step: ${init1.step.number}")
        }

        sendInit1(PacketBody8Init1(client.role.out, step))
    }

    private fun handleCommand(body: PacketBody2Command) {
        val command = body.parse().simplifyOne()
        Ts3Debugging.debug(command.build())

        when {
            command.name.equals("initivexpand", ignoreCase = true) -> {
                val decoder = Base64.getDecoder()
                val alpha = decoder.decode(command["alpha"].value)
                val beta = decoder.decode(command["beta"].value)
                val omega = decoder.decode(command["omega"].value)

                client.setSecureParameters(Ts3Crypt.cryptoInit(alpha, beta, omega, client.identity))
                sendClientInit()
                client.commandProcessor = client
                client.setState(ClientConnectionState.RETRIEVING_DATA)
            }

            command.name.equals("initivexpand2", ignoreCase = true) -> {
                val ot = command["ot"].value
                require(ot == "1") { "ot constant != 1: $ot" }

                val decoder = Base64.getDecoder()
                val license = decoder.decode(command["l"].value)
                val beta = decoder.decode(command["beta"].value)
                val omega = decoder.decode(command["omega"].value)
                val proof = decoder.decode(command["proof"].value)

                val keyPair = Ts3Crypt.generateKeypair()
                val publicKey = Ts3Crypt.decodePublicKey(omega)
                if (!Ts3Crypt.verifySignature(publicKey, license, proof)) {
                    throw SecurityException("invalid proof signature: ${Ts3Debugging.getHex(proof)}")
                }

                val signature = Ts3Crypt.generateClientEkProof(keyPair.key, beta, client.identity)
                val encoder = Base64.getEncoder()
                client.writePacket(
                    PacketBody2Command(
                        ProtocolRole.CLIENT,
                        SingleCommand(
                            "clientek",
                            ProtocolRole.CLIENT,
                            CommandSingleParameter("ek", encoder.encodeToString(keyPair.key)),
                            CommandSingleParameter("proof", encoder.encodeToString(signature)),
                        ),
                    ),
                )

                val currentAlpha = alphaBytes
                    ?: throw IllegalStateException("Missing clientinitiv alpha challenge")
                client.setSecureParameters(Ts3Crypt.cryptoInit2(license, currentAlpha, beta, keyPair.value))
                alphaBytes = null

                sendClientInit()
                client.commandProcessor = client
                client.setState(ClientConnectionState.RETRIEVING_DATA)
            }

            command.name == "error" -> {
                client.setState(ClientConnectionState.DISCONNECTED)
                throw IOException(command["msg"].value)
            }

            else -> throw IOException("Unknown Init command: ${command.name}")
        }
    }

    private fun sendInit1(packet: PacketBody8Init1) {
        packet.setVersion(INIT1_VERSION)
        client.writePacket(packet)
    }

    private fun createInitIv(): SingleCommand {
        val alpha = ByteArray(10).also(random::nextBytes)
        alphaBytes = alpha

        val initiv = SingleCommand("clientinitiv", ProtocolRole.CLIENT)
        initiv.add(CommandSingleParameter("alpha", Base64.getEncoder().encodeToString(alpha)))
        initiv.add(CommandSingleParameter("omega", client.identity.publicKeyString))
        initiv.add(CommandSingleParameter("ot", "1"))

        val address = client.remoteSocketAddress?.address
        if (address != null) {
            initiv.add(CommandSingleParameter("ip", address.hostAddress))
        }
        return initiv
    }

    private fun sendClientInit() {
        val clientinit = SingleCommand(
            "clientinit",
            ProtocolRole.CLIENT,
            CommandSingleParameter("client_nickname", client.nickname),
            CommandSingleParameter(
                "client_version",
                client.getOption("client.version_string", String::class.java)
                    ?: "3.?.? [Build: 5680278000]",
            ),
            CommandSingleParameter(
                "client_platform",
                client.getOption("client.version_platform", String::class.java) ?: "Windows",
            ),
            CommandSingleParameter(
                "client_version_sign",
                client.getOption("client.version_sign", String::class.java)
                    ?: "DX5NIYLvfJEUjuIbCidnoeozxIDRRkpq3I9vVMBmE9L2qnekOoBzSenkzsg2lC9CMv8K5hkEzhr2TYUYSwUXCg==",
            ),
            CommandSingleParameter("client_input_hardware", "1"),
            CommandSingleParameter("client_output_hardware", "1"),
            CommandSingleParameter(
                "client_default_channel",
                client.getOption("client.default_channel", String::class.java),
            ),
            CommandSingleParameter(
                "client_default_channel_password",
                client.getOption("client.default_channel_password", String::class.java),
            ),
            CommandSingleParameter(
                "client_server_password",
                client.getOption("client.server_password", String::class.java),
            ),
            CommandSingleParameter(
                "client_nickname_phonetic",
                client.getOption("client.nickname_phonetic", String::class.java),
            ),
            CommandSingleParameter("client_meta_data", ""),
            CommandSingleParameter(
                "client_default_token",
                client.getOption("client.default_token", String::class.java),
            ),
            CommandSingleParameter(
                "client_key_offset",
                client.identity.keyOffset.toString(),
            ),
            CommandSingleParameter(
                "hwid",
                client.getOption("client.hwid", String::class.java) ?: "+LyYqbDqOvEEpN5pdAbF8/v5kZ0=",
            ),
        )

        Ts3Debugging.debug(clientinit.build())
        client.writePacket(PacketBody2Command(ProtocolRole.CLIENT, clientinit))
    }

    private companion object {
        val INIT1_VERSION = byteArrayOf(0x0C, 0xFF.toByte(), 0xD2.toByte(), 0xFE.toByte())
    }
}

internal fun solveInit1Puzzle(
    xBytes: ByteArray,
    nBytes: ByteArray,
    level: Int,
): ByteArray {
    require(level in 0..1_000_000) { "RSA challenge level is not within an acceptable range" }
    val x = BigInteger(1, xBytes)
    val n = BigInteger(1, nBytes)
    var acc = x.mod(n)
    repeat(level) {
        acc = acc.multiply(acc).mod(n)
    }
    return encodeUnsigned64Bytes(acc)
}

internal fun encodeUnsigned64Bytes(value: BigInteger): ByteArray {
    val raw = value.toByteArray()
    val out = ByteArray(64)
    val srcPos = (raw.size - 64).coerceAtLeast(0)
    val copyLen = raw.size.coerceAtMost(64)
    val dstPos = 64 - copyLen
    System.arraycopy(raw, srcPos, out, dstPos, copyLen)
    return out
}
