package io.github.mewshiam.starclient.protocol

import com.github.manevolent.ts3j.command.CommandException
import com.github.manevolent.ts3j.command.SingleCommand
import com.github.manevolent.ts3j.command.parameter.CommandParameter
import com.github.manevolent.ts3j.command.parameter.CommandSingleParameter
import com.github.manevolent.ts3j.util.Ts3String
import com.github.manevolent.ts3j.api.TextMessageTargetMode
import com.github.manevolent.ts3j.audio.Microphone
import com.github.manevolent.ts3j.event.ChannelCreateEvent
import com.github.manevolent.ts3j.event.ChannelDeletedEvent
import com.github.manevolent.ts3j.event.ChannelEditedEvent
import com.github.manevolent.ts3j.event.ChannelGroupListEvent
import com.github.manevolent.ts3j.event.ChannelListEvent
import com.github.manevolent.ts3j.event.ChannelMovedEvent
import com.github.manevolent.ts3j.event.ChannelSubscribedEvent
import com.github.manevolent.ts3j.event.ChannelUnsubscribedEvent
import com.github.manevolent.ts3j.event.ClientChannelGroupChangedEvent
import com.github.manevolent.ts3j.event.ClientJoinEvent
import com.github.manevolent.ts3j.event.ClientLeaveEvent
import com.github.manevolent.ts3j.event.ClientMovedEvent
import com.github.manevolent.ts3j.event.ClientPokeEvent
import com.github.manevolent.ts3j.event.ClientUpdatedEvent
import com.github.manevolent.ts3j.event.DisconnectedEvent
import com.github.manevolent.ts3j.event.ServerEditedEvent
import com.github.manevolent.ts3j.event.ServerGroupClientAddedEvent
import com.github.manevolent.ts3j.event.ServerGroupClientDeletedEvent
import com.github.manevolent.ts3j.event.ServerGroupListEvent
import com.github.manevolent.ts3j.event.TS3Listener
import com.github.manevolent.ts3j.event.TextMessageEvent
import com.github.manevolent.ts3j.event.UnknownTeamspeakEvent
import com.github.manevolent.ts3j.enums.CodecType
import com.github.manevolent.ts3j.protocol.ProtocolRole
import com.github.manevolent.ts3j.protocol.packet.PacketBody0Voice
import com.github.manevolent.ts3j.protocol.packet.PacketBody1VoiceWhisper
import com.github.manevolent.ts3j.protocol.packet.PacketBody2Command
import com.github.manevolent.ts3j.protocol.PacketKind
import com.github.manevolent.ts3j.protocol.client.ClientConnectionState
import com.github.manevolent.ts3j.protocol.socket.client.AbstractTeamspeakClientSocket
import com.github.manevolent.ts3j.protocol.socket.client.LocalTeamspeakClientSocket
import org.bouncycastle.crypto.InvalidCipherTextException
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

class Ts3jSessionClient(
    private val dnsServersProvider: () -> List<String> = { emptyList() },
) : Ts3SessionClient {
    private val generation = AtomicLong(0L)
    private val disconnectedToken = AtomicLong(-1L)
    private val snapshotStore = SessionSnapshotStore()

    @Volatile
    private var socket: LocalTeamspeakClientSocket? = null

    @Volatile
    private var listener: Ts3SessionListener? = null

    @Volatile
    private var voiceSource: EncodedVoiceSource? = null

    private val commandExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ts3-cmd-ack").apply { isDaemon = true }
    }

    private val pendingStreamStartedLatch = AtomicReference<CountDownLatch?>(null)
    private val pendingStreamStartedId = AtomicReference<String?>(null)

    override fun connect(
        config: ServerConfig,
        identityMaterial: String,
        listener: Ts3SessionListener,
    ) {
        val normalized = config.normalized()
        val validationError = normalized.validationError()
        require(validationError == null) { validationError ?: "Invalid server configuration" }

        disconnectQuietly()
        val token = generation.incrementAndGet()
        disconnectedToken.set(-1L)
        this.listener = listener
        snapshotStore.clear()
        emitStatus(token, ConnectionStatus(ConnectionPhase.CONNECTING))

        val identity = Ts3IdentityCodec.decode(identityMaterial)
        val client = StarTeamspeakClientSocket()
        client.onServerNameReceived = { name ->
            snapshotStore.setServerName(name)
            publishSnapshotWhenConnected(client, token)
        }
        val asynchronousFailure = AtomicReference<Throwable?>(null)
        socket = client

        client.setIdentity(identity)
        client.setNickname(normalized.nickname)
        client.setHWID(identity.uid.toBase64())
        client.setMicrophone(voiceSource?.toMicrophone())
        client.setExceptionHandler { error ->
            if (token == generation.get()) {
                if (isTransientHandshakeDecryptError(error, client.state)) {
                    logFailure("transient handshake packet read failure", error)
                    return@setExceptionHandler
                }
                asynchronousFailure.compareAndSet(null, error)
                logFailure("background protocol failure", error)
                emitStatus(
                    token,
                    ConnectionStatus(
                        ConnectionPhase.ERROR,
                        error.conciseMessage(),
                        retryable = error.isRetryableConnectionFailure(),
                    ),
                )
            }
        }
        client.setVoiceHandler { packet ->
            try {
                forwardVoicePacket(packet, token)
            } catch (error: RuntimeException) {
                logFailure("voice callback rejected", error)
            }
        }
        client.setWhisperHandler { packet ->
            try {
                forwardWhisperPacket(packet, token)
            } catch (error: RuntimeException) {
                logFailure("whisper callback rejected", error)
            }
        }
        client.addListener(createListener(client, token))

        try {
            val endpoint = ServerEndpointResolver.resolve(
                rawHost = normalized.host,
                explicitPort = normalized.port,
                networkDnsServers = dnsServersProvider(),
            )
            val address = InetSocketAddress(
                InetAddress.getByName(endpoint.host),
                endpoint.port,
            )
            logDiagnostic("connecting to ${endpoint.host} (${address.address.hostAddress}:${address.port})")
            client.connect(address, normalized.password.takeIf(String::isNotBlank), CONNECT_TIMEOUT_MS)
            if (token != generation.get()) {
                runCatching { client.close() }
                if (socket === client) socket = null
                return
            }
            try {
                client.subscribeAll()
            } catch (error: CommandException) {
                logDiagnostic("event subscriptions unavailable: ${error.conciseMessage()}")
            }
            if (token != generation.get()) {
                runCatching { client.close() }
                if (socket === client) socket = null
                return
            }
            publishSnapshot(token)
            emitStatus(token, ConnectionStatus(ConnectionPhase.CONNECTED))
            queryInitialSessionDetails(client, token)
        } catch (error: Throwable) {
            val reportedError = asynchronousFailure.get() ?: error.withNetworkDiagnostics(client)
            logFailure("connection failed", reportedError)
            if (token == generation.get()) {
                emitStatus(
                    token,
                    ConnectionStatus(
                        ConnectionPhase.ERROR,
                        reportedError.conciseMessage(),
                        retryable = reportedError.isRetryableConnectionFailure(),
                    ),
                )
            }
            runCatching { client.close() }
            if (socket === client) socket = null
            throw reportedError
        }
    }

    override fun disconnect(reason: String) {
        val current = socket ?: run {
            listener?.onStatusChanged(ConnectionStatus())
            return
        }
        val token = generation.incrementAndGet()
        disconnectedToken.set(token)
        listener?.onStatusChanged(ConnectionStatus(ConnectionPhase.DISCONNECTING))
        try {
            runCatching { current.disconnect(reason) }
        } finally {
            runCatching { current.close() }
            if (socket === current) socket = null
            listener?.onSnapshotChanged(SessionSnapshot.Empty)
            listener?.onStatusChanged(ConnectionStatus())
        }
    }

    override fun setVoiceSource(source: EncodedVoiceSource?) {
        voiceSource = source
        socket?.setMicrophone(source?.toMicrophone())
    }

    override fun joinChannel(channelId: Int, password: String) {
        require(channelId > 0) { "Invalid channel ID" }
        val current = requireConnectedClient()
        try {
            current.joinChannel(channelId, password)
        } catch (error: Throwable) {
            if (error.isTransportFailure()) checkConnectionHealth()
            throw error
        }
        snapshotStore.updateParticipant(current.clientId) { participant ->
            participant.copy(channelId = channelId)
        }
        snapshotStore.setChannelSubscribed(channelId, true)
        publishSnapshot(generation.get())
        queryActiveStreams(current)
    }

    override fun subscribeChannel(channelId: Int) {
        require(channelId > 0) { "Invalid channel ID" }
        val current = requireConnectedClient()
        executeCheckedCommand(current, "channelsubscribe", "cid" to channelId.toString())
        snapshotStore.setChannelSubscribed(channelId, true)
        publishSnapshot(generation.get())
    }

    override fun unsubscribeChannel(channelId: Int) {
        require(channelId > 0) { "Invalid channel ID" }
        val current = requireConnectedClient()
        executeCheckedCommand(current, "channelunsubscribe", "cid" to channelId.toString())
        snapshotStore.setChannelSubscribed(channelId, false)
        publishSnapshot(generation.get())
    }

    override fun subscribeAllChannels() {
        val current = requireConnectedClient()
        try {
            current.subscribeAll()
        } catch (error: Throwable) {
            if (error.isTransportFailure()) checkConnectionHealth()
            throw error
        }
        publishSnapshot(generation.get())
    }

    override fun requestClientInfo(clientId: Int) {
        if (clientId <= 0) return
        val current = socket?.takeIf { it.isConnected } ?: return
        val token = generation.get()
        sendRawCommand("clientinfo", "clid" to clientId.toString()) { resp ->
            val map = resp?.toMap() ?: return@sendRawCommand
            mergeClientInfo(clientId, map, current, token)
        }
    }

    override fun addServerGroupClient(serverGroupId: Int, clientDatabaseId: Int) {
        require(serverGroupId > 0 && clientDatabaseId > 0) {
            "Invalid server group or client database ID"
        }
        val current = requireConnectedClient()
        try {
            current.serverGroupAddClient(serverGroupId, clientDatabaseId)
        } catch (error: Throwable) {
            if (error.isTransportFailure()) checkConnectionHealth()
            throw error
        }
        snapshotStore.addServerGroupToDatabaseClient(clientDatabaseId, serverGroupId)
        publishSnapshot(generation.get())
    }

    override fun removeServerGroupClient(serverGroupId: Int, clientDatabaseId: Int) {
        require(serverGroupId > 0 && clientDatabaseId > 0) {
            "Invalid server group or client database ID"
        }
        val current = requireConnectedClient()
        try {
            current.serverGroupRemoveClient(serverGroupId, clientDatabaseId)
        } catch (error: Throwable) {
            if (error.isTransportFailure()) checkConnectionHealth()
            throw error
        }
        snapshotStore.removeServerGroupFromDatabaseClient(clientDatabaseId, serverGroupId)
        publishSnapshot(generation.get())
    }

    override fun setClientChannelGroup(channelId: Int, channelGroupId: Int, clientDatabaseId: Int) {
        require(channelId > 0 && channelGroupId > 0 && clientDatabaseId > 0) {
            "Invalid channel, group, or client database ID"
        }
        val current = requireConnectedClient()
        executeCheckedCommand(
            current,
            "setclientchannelgroup",
            "cgid" to channelGroupId.toString(),
            "cid" to channelId.toString(),
            "cldbid" to clientDatabaseId.toString(),
        )
        snapshotStore.setChannelGroupForDatabaseClient(channelId, clientDatabaseId, channelGroupId)
        publishSnapshot(generation.get())
    }

    private fun executeCheckedCommand(
        client: LocalTeamspeakClientSocket,
        name: String,
        vararg params: Pair<String, String>,
    ) {
        val cmd = SingleCommand(
            name,
            ProtocolRole.CLIENT,
            params.map { (k, v) -> Ts3Parameter(k, v) },
        )
        try {
            client.executeCommand(cmd).get(5_000L)
        } catch (error: Throwable) {
            if (error.isTransportFailure()) checkConnectionHealth()
            throw error
        }
    }

    private fun requireConnectedClient(): LocalTeamspeakClientSocket {
        val current = socket
        if (current != null && current.isConnected) return current
        if (current != null) checkConnectionHealth()
        error("Not connected to a TeamSpeak server")
    }

    override fun sendTextMessage(target: ChatTarget, targetId: Int, message: String) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return
        val current = requireConnectedClient()
        try {
            when (target) {
                ChatTarget.SERVER -> current.sendServerMessage(trimmed)
                ChatTarget.CHANNEL -> {
                    val channelId = if (targetId > 0) targetId else snapshotStore.snapshot().currentChannelId ?: 0
                    if (channelId > 0) current.sendChannelMessage(channelId, trimmed)
                }
                ChatTarget.PRIVATE -> {
                    if (targetId > 0) current.sendPrivateMessage(targetId, trimmed)
                }
            }
        } catch (error: Throwable) {
            if (error.isTransportFailure()) checkConnectionHealth()
            throw error
        }
    }

    override fun pokeClient(clientId: Int, message: String) {
        val current = requireConnectedClient()
        try {
            current.clientPoke(clientId, message.trim().take(100))
        } catch (error: Throwable) {
            if (error.isTransportFailure()) checkConnectionHealth()
            throw error
        }
    }

    override fun setAway(away: Boolean, message: String) {
        sendRawCommand(
            "clientupdate",
            "client_away" to if (away) "1" else "0",
            "client_away_message" to message.trim().take(80),
        )
        val ownId = socket?.takeIf { it.isConnected }?.clientId ?: return
        snapshotStore.updateParticipant(ownId) {
            it.copy(isAway = away, awayMessage = if (away) message.trim() else "")
        }
        publishSnapshot(generation.get())
    }

    override fun changeNickname(nickname: String) {
        val trimmed = nickname.trim()
        if (trimmed.length !in 3..30) return
        val current = requireConnectedClient()
        current.setNickname(trimmed)
        snapshotStore.updateParticipant(current.clientId) { it.copy(nickname = trimmed) }
        publishSnapshot(generation.get())
    }

    override fun kickClient(clientId: Int, fromServer: Boolean, reason: String) {
        val current = requireConnectedClient()
        val safeReason = reason.trim().take(80)
        if (fromServer) {
            current.kick(listOf(clientId), safeReason)
        } else {
            sendRawCommand(
                "clientkick",
                "clid" to clientId.toString(),
                "reasonid" to "4",
                "reasonmsg" to safeReason,
            )
        }
    }

    fun checkConnectionHealth(nowMs: Long = System.currentTimeMillis()): Boolean {
        val token = generation.get()
        val current = socket ?: return false
        val health = evaluateConnectionHealth(
            isConnected = current.isConnected,
            lastResponseMs = readLastResponseMs(current),
            nowMs = nowMs,
            heartbeatTimeoutMs = HEARTBEAT_TIMEOUT_MS,
        )
        if (health.isHealthy) return true

        logDiagnostic("connection health check failed: ${health.reason} (state=${current.state})")
        notifyDisconnectedOnce(
            client = current,
            token = token,
            reason = health.reason ?: "Connection lost",
            retryable = true,
        )
        return false
    }

    private fun readLastResponseMs(current: LocalTeamspeakClientSocket): Long? =
        runCatching { (lastResponseField?.get(current) as? Number)?.toLong() }.getOrNull()

    fun sampleDiagnostics(): ConnectionDiagnostics {
        val current = socket?.takeIf { it.isConnected } ?: return ConnectionDiagnostics()
        // ts3j stores ping RTT samples in seconds (rttNano / 1_000_000_000.0), while returning
        // AbstractTeamspeakClientSocket.TIMEOUT (30_000.0) before the first PONG arrives. It also trims
        // index 4 instead of index 0, leaving getPing().key pinned to the first sample; read the newest
        // sample at the tail when available and fall back to current.ping.key.
        val rawPingSeconds = readLatestPingSeconds(current) ?: runCatching { current.ping.key }.getOrNull()
        val pingMs = rawSecondsToPingMs(rawPingSeconds)
        return ConnectionDiagnostics(pingMs = pingMs, packetLossPercent = 0f)
    }

    private fun readLatestPingSeconds(current: LocalTeamspeakClientSocket): Double? {
        val list = runCatching { pingsField?.get(current) as? List<*> }.getOrNull() ?: return null
        return synchronized(list) {
            (list.lastOrNull() as? Number)?.toDouble()
        }
    }

    override fun startStream(
        type: StreamType,
        width: Int,
        height: Int,
        fps: Int,
        bitrateKbps: Int,
        hasAudio: Boolean,
    ): String {
        val latch = CountDownLatch(1)
        pendingStreamStartedLatch.set(latch)
        pendingStreamStartedId.set(null)
        val serverIdRef = AtomicReference<String?>(null)
        val ownClientId = socket?.takeIf { it.isConnected }?.clientId ?: 0
        sendRawCommand(
            "setupstream",
            "name" to if (type == StreamType.SCREEN) "Screen" else "Camera",
            "type" to type.value.toString(),
            "bitrate" to bitrateKbps.toString(),
            "accessibility" to "1",
            "mode" to "1",
            "viewer_limit" to "0",
            "audio" to if (hasAudio) "1" else "0",
        ) { resp ->
            val serverStreamId = resp?.get("id")?.value
                ?: resp?.get("streamid")?.value
            if (!serverStreamId.isNullOrBlank()) {
                serverIdRef.set(serverStreamId)
                val streamInfo = Ts6StreamInfo(
                    streamId = serverStreamId,
                    clientId = ownClientId,
                    type = type,
                    width = width,
                    height = height,
                    fps = fps,
                    bitrate = bitrateKbps,
                    description = if (type == StreamType.SCREEN) "Screen" else "Camera",
                )
                snapshotStore.putStream(streamInfo)
                publishSnapshot(generation.get())
                listener?.onStreamStarted(streamInfo)
                latch.countDown()
            }
        }
        val completed = latch.await(5000, TimeUnit.MILLISECONDS)
        if (!completed) {
            logDiagnostic("startStream: TIMEOUT aguardando ID do servidor — usando fallback UUID")
        }
        pendingStreamStartedLatch.set(null)
        val finalId = serverIdRef.get() ?: pendingStreamStartedId.get() ?: UUID.randomUUID().toString()
        logDiagnostic("startStream resolved id=$finalId")
        return finalId
    }

    override fun stopStream(streamId: String) {
        sendRawCommand(
            "stopstream",
            "id" to streamId,
            "reason" to "1",
        )
        snapshotStore.removeStream(streamId)
        publishSnapshot(generation.get())
    }

    override fun requestJoinStream(targetClientId: Int, streamId: String) {
        sendRawCommand(
            "joinstreamrequest",
            "id" to streamId,
            "clid" to targetClientId.toString(),
            "msg" to "",
            "is_remove" to "0",
        )
    }

    override fun leaveStream(targetClientId: Int, streamId: String) {
        sendRawCommand(
            "joinstreamrequest",
            "id" to streamId,
            "clid" to targetClientId.toString(),
            "msg" to "",
            "is_remove" to "1",
        )
    }

    override fun respondJoinStreamRequest(targetClientId: Int, streamId: String, allow: Boolean, offer: String?) {
        val params = mutableListOf(
            "id" to streamId,
            "clid" to targetClientId.toString(),
            "msg" to "",
        )
        if (!offer.isNullOrBlank()) {
            val formattedOffer = if (offer.endsWith("\r\n")) offer else offer.trimEnd() + "\r\n"
            params.add("offer" to formattedOffer)
        }
        params.add("decision" to if (allow) "1" else "0")
        sendRawCommand("respondjoinstreamrequest", *params.toTypedArray())
    }

    override fun sendStreamSignaling(targetClientId: Int, streamId: String, payload: String) {
        sendRawCommand(
            "streamsignaling",
            "id" to streamId,
            "clid" to targetClientId.toString(),
            "json" to payload,
        )
    }

    override fun requestStreamInfo(targetClientId: Int) {
        sendRawCommand(
            "requeststreaminfo",
            "clid" to targetClientId.toString(),
        )
    }

    private fun sendRawCommand(
        name: String,
        vararg params: Pair<String, String>,
        onSuccess: ((SingleCommand?) -> Unit)? = null,
    ) {
        val current = socket ?: error("Not connected to a TeamSpeak server")
        if (!current.isConnected) {
            checkConnectionHealth()
            error("Not connected to a TeamSpeak server")
        }
        try {
            val cmd = SingleCommand(
                name,
                ProtocolRole.CLIENT,
                params.map { (k, v) -> Ts3Parameter(k, v) },
            )
            val paramStr = params.joinToString(" ") { "${it.first}=${it.second}" }
            logDiagnostic("-> SEND [$name]: $paramStr")
            val response = current.executeCommand(cmd)
            commandExecutor.execute {
                try {
                    val result = response.get(5000L)
                    logDiagnostic("<- ACK [$name]: success ($result)")
                    val firstCmd = result.firstOrNull()
                    onSuccess?.invoke(firstCmd)
                } catch (cmdErr: Throwable) {
                    logDiagnostic("<- ERR [$name]: ${cmdErr.message}")
                    if (cmdErr.isTransportFailure()) checkConnectionHealth()
                }
            }
        } catch (error: Throwable) {
            logFailure("failed to send command $name", error)
            if (error.isTransportFailure()) checkConnectionHealth()
        }
    }

    /**
     * Preserves exact parameter values without calling .trim() before escaping.
     * Standard CommandSingleParameter.toString() trims whitespace, stripping
     * required trailing CRLF from SDP descriptions, which breaks WebRTC parsing.
     */
    internal class Ts3Parameter(
        private val key: String,
        private var value: String,
    ) : CommandParameter {
        override fun getName(): String = key
        override fun getValue(): String = value
        override fun set(p0: Char) { value = p0.toString() }
        override fun set(p0: String?) { value = p0.orEmpty() }
        override fun set(p0: Boolean) { value = if (p0) "1" else "0" }
        override fun set(p0: Byte) { value = p0.toString() }
        override fun set(p0: Short) { value = p0.toString() }
        override fun set(p0: Int) { value = p0.toString() }
        override fun set(p0: Long) { value = p0.toString() }
        override fun set(p0: Float) { value = p0.toString() }
        override fun set(p0: Double) { value = p0.toString() }
        override fun toString(): String = "$key=${Ts3String.escape(value)}"
    }

    private fun queryInitialSessionDetails(client: LocalTeamspeakClientSocket, token: Long) {
        val ownId = client.clientId
        commandExecutor.execute {
            if (token != generation.get() || !client.isConnected) return@execute
            if (ownId > 0) {
                requestClientInfo(ownId)
            }
            try {
                Thread.sleep(300)
            } catch (ignored: InterruptedException) {}
            if (token != generation.get() || !client.isConnected) return@execute
            val otherParticipants = snapshotStore.snapshot().participants.filter { it.id != ownId }
            for (p in otherParticipants) {
                requestStreamInfo(p.id)
            }
        }
    }

    private fun queryActiveStreams(client: LocalTeamspeakClientSocket) {
        val ownId = client.clientId
        commandExecutor.execute {
            try {
                Thread.sleep(300)
            } catch (ignored: InterruptedException) {}
            val otherParticipants = snapshotStore.snapshot().participants.filter { it.id != ownId }
            for (p in otherParticipants) {
                requestStreamInfo(p.id)
            }
        }
    }

    override fun close() {
        generation.incrementAndGet()
        val current = socket
        socket = null
        runCatching { current?.close() }
        snapshotStore.clear()
        voiceSource = null
        listener = null
    }

    private fun createListener(
        client: LocalTeamspeakClientSocket,
        token: Long,
    ): TS3Listener = object : TS3Listener {
        override fun onDisconnected(event: DisconnectedEvent) {
            val reasonMsg = event.reasonMessage?.takeIf(String::isNotBlank)
            val detail = if (reasonMsg != null) {
                "Server closed the connection (${event.reasonId}): $reasonMsg"
            } else {
                "Server closed the connection (${event.reasonId})"
            }
            notifyDisconnectedOnce(
                client = client,
                token = token,
                reason = detail,
                retryable = event.reasonId !in TERMINAL_DISCONNECT_REASONS,
            )
        }

        override fun onServerEdit(event: ServerEditedEvent) {
            val updatedName = event.map?.get("virtualserver_name")?.trim()
            if (!updatedName.isNullOrEmpty()) {
                snapshotStore.setServerName(updatedName)
                publishSnapshotWhenConnected(client, token)
            }
        }

        override fun onServerGroupList(event: ServerGroupListEvent) {
            val map = event.map ?: return
            val id = map.intValue("sgid") ?: return
            val name = map["name"].orEmpty()
            snapshotStore.putServerGroup(
                Ts3Group(
                    id = id,
                    name = name,
                    sortId = map.intValue("sortid") ?: 0,
                    nameMode = map.intValue("namemode") ?: 0,
                    iconId = map["iconid"]?.toLongOrNull() ?: 0L,
                    type = map.intValue("type") ?: 1,
                ),
            )
            publishSnapshotWhenConnected(client, token)
        }

        override fun onChannelGroupList(event: ChannelGroupListEvent) {
            val map = event.map ?: return
            val id = map.intValue("cgid") ?: return
            val name = map["name"].orEmpty()
            snapshotStore.putChannelGroup(
                Ts3Group(
                    id = id,
                    name = name,
                    sortId = map.intValue("sortid") ?: 0,
                    nameMode = map.intValue("namemode") ?: 0,
                    iconId = map["iconid"]?.toLongOrNull() ?: 0L,
                    type = map.intValue("type") ?: 1,
                ),
            )
            publishSnapshotWhenConnected(client, token)
        }

        override fun onChannelSubscribed(event: ChannelSubscribedEvent) {
            snapshotStore.setChannelSubscribed(event.channelId, true)
            publishSnapshotWhenConnected(client, token)
        }

        override fun onChannelUnsubscribed(event: ChannelUnsubscribedEvent) {
            snapshotStore.setChannelSubscribed(event.channelId, false)
            publishSnapshotWhenConnected(client, token)
        }

        override fun onClientChannelGroupChanged(event: ClientChannelGroupChangedEvent) {
            snapshotStore.updateParticipant(event.clientId) {
                it.copy(channelGroupId = event.channelGroupId)
            }
            publishSnapshotWhenConnected(client, token)
        }

        override fun onServerGroupClientAdded(event: ServerGroupClientAddedEvent) {
            val dbId = event.map?.intValue("cldbid") ?: event.clientId
            snapshotStore.addServerGroupToDatabaseClient(dbId, event.serverGroupId)
            publishSnapshotWhenConnected(client, token)
        }

        override fun onServerGroupClientDeleted(event: ServerGroupClientDeletedEvent) {
            val dbId = event.map?.intValue("cldbid") ?: event.clientId
            snapshotStore.removeServerGroupFromDatabaseClient(dbId, event.serverGroupId)
            publishSnapshotWhenConnected(client, token)
        }

        override fun onChannelList(event: ChannelListEvent) {
            snapshotStore.putChannel(event.map.toChannel(event.channelId))
            publishSnapshotWhenConnected(client, token)
        }

        override fun onClientJoin(event: ClientJoinEvent) {
            if (event.clientType == REGULAR_CLIENT_TYPE) {
                snapshotStore.putParticipant(event.toParticipant())
                publishSnapshotWhenConnected(client, token)
                if (client.isConnected && event.clientId != client.clientId) {
                    commandExecutor.execute {
                        requestStreamInfo(event.clientId)
                    }
                }
            }
        }

        override fun onClientLeave(event: ClientLeaveEvent) {
            snapshotStore.removeParticipant(event.clientId)
            snapshotStore.removeStreamsByClient(event.clientId)
            publishSnapshotWhenConnected(client, token)
        }

        override fun onClientMoved(event: ClientMovedEvent) {
            snapshotStore.updateParticipant(event.clientId) { it.copy(channelId = event.targetChannelId) }
            publishSnapshotWhenConnected(client, token)
        }

        override fun onClientChanged(event: ClientUpdatedEvent) {
            snapshotStore.updateParticipant(event.clientId) { it.withUpdates(event.map) }
            publishSnapshotWhenConnected(client, token)
        }

        override fun onChannelCreate(event: ChannelCreateEvent) {
            snapshotStore.putChannel(event.map.toChannel(event.channelId))
            publishSnapshotWhenConnected(client, token)
        }

        override fun onChannelDeleted(event: ChannelDeletedEvent) {
            snapshotStore.removeChannel(event.channelId)
            publishSnapshotWhenConnected(client, token)
        }

        override fun onChannelEdit(event: ChannelEditedEvent) {
            snapshotStore.updateChannel(event.channelId) { it.withUpdates(event.map) }
            publishSnapshotWhenConnected(client, token)
        }

        override fun onChannelMoved(event: ChannelMovedEvent) {
            snapshotStore.updateChannel(event.channelId) {
                it.copy(parentId = event.channelParentId, orderAfterId = event.channelOrder)
            }
            publishSnapshotWhenConnected(client, token)
        }

        override fun onTextMessage(event: TextMessageEvent) {
            if (token != generation.get()) return
            val mode = event.targetMode ?: return
            val target = when (mode) {
                TextMessageTargetMode.SERVER -> ChatTarget.SERVER
                TextMessageTargetMode.CHANNEL -> ChatTarget.CHANNEL
                TextMessageTargetMode.CLIENT -> ChatTarget.PRIVATE
            }
            val ownId = socket?.takeIf { it.isConnected }?.clientId
            val senderId = event.invokerId
            val isOwn = ownId != null && senderId == ownId
            val peerId = when (target) {
                ChatTarget.SERVER -> 0
                ChatTarget.CHANNEL -> snapshotStore.snapshot().currentChannelId ?: 0
                ChatTarget.PRIVATE -> if (isOwn) event.targetClientId else senderId
            }
            val message = event.message.orEmpty()
            if (message.isBlank()) return
            listener?.onChatMessage(
                ChatMessage(
                    target = target,
                    targetId = peerId,
                    senderId = senderId,
                    senderName = event.invokerName.orEmpty().ifBlank { "Client #$senderId" },
                    message = message,
                    isOwn = isOwn,
                ),
            )
        }

        override fun onClientPoke(event: ClientPokeEvent) {
            if (token != generation.get()) return
            val senderId = event.invokerId
            listener?.onPokeReceived(
                PokeNotification(
                    senderId = senderId,
                    senderName = event.invokerName.orEmpty().ifBlank { "Client #$senderId" },
                    message = event.message.orEmpty(),
                ),
            )
        }

        override fun onUnknownEvent(event: UnknownTeamspeakEvent) {
            if (token != generation.get()) return
            handleUnknownTeamspeakEvent(event, client, token)
        }
    }

    private fun handleUnknownTeamspeakEvent(
        event: UnknownTeamspeakEvent,
        client: LocalTeamspeakClientSocket,
        token: Long,
    ) {
        val map = event.map ?: emptyMap()
        logDiagnostic("unknown event: ${event.command} params=$map")
        when (event.command) {
            "notifystreamstarted", "notifystreaminfo" -> {
                val streamId = map["id"] ?: map["streamid"].orEmpty()
                val clid = map["clid"]?.toIntOrNull() ?: event.invokerId
                if (streamId.isNotBlank() && clid > 0) {
                    val typeStr = map["type"] ?: "1"
                    val name = map["name"].orEmpty()
                    val stream = Ts6StreamInfo(
                        streamId = streamId,
                        clientId = clid,
                        type = StreamType.fromValue(typeStr, name),
                        width = map["width"]?.toIntOrNull() ?: 1280,
                        height = map["height"]?.toIntOrNull() ?: 720,
                        fps = map["fps"]?.toIntOrNull() ?: 30,
                        bitrate = map["bitrate"]?.toIntOrNull() ?: 4608,
                        description = name,
                    )
                    logDiagnostic("Stream info/started: id=$streamId by clid=$clid type=${stream.type} (${stream.description})")
                    snapshotStore.putStream(stream)
                    publishSnapshotWhenConnected(client, token)
                    listener?.onStreamStarted(stream)

                    val ownId = socket?.takeIf { it.isConnected }?.clientId
                    if (ownId != null && clid == ownId) {
                        pendingStreamStartedId.set(streamId)
                        pendingStreamStartedLatch.get()?.countDown()
                    }
                }
            }
            "notifystreamstopped" -> {
                val streamId = map["id"] ?: map["streamid"].orEmpty()
                val clid = map["clid"]?.toIntOrNull() ?: event.invokerId
                logDiagnostic("Stream stopped: id=$streamId by clid=$clid")
                snapshotStore.removeStream(streamId)
                publishSnapshotWhenConnected(client, token)
                listener?.onStreamStopped(streamId, clid)
            }
            "notifystreamupdated" -> {
                val streamId = map["id"] ?: map["streamid"].orEmpty()
                val existing = snapshotStore.getStream(streamId)
                if (existing != null) {
                    val updated = existing.copy(
                        width = map["width"]?.toIntOrNull() ?: existing.width,
                        height = map["height"]?.toIntOrNull() ?: existing.height,
                        fps = map["fps"]?.toIntOrNull() ?: existing.fps,
                        bitrate = map["bitrate"]?.toIntOrNull() ?: existing.bitrate,
                    )
                    snapshotStore.putStream(updated)
                    publishSnapshotWhenConnected(client, token)
                }
            }
            "notifystreamsignaling" -> {
                val streamId = map["id"] ?: map["streamid"].orEmpty()
                val clid = map["clid"]?.toIntOrNull() ?: event.invokerId
                val payload = map["json"] ?: map["msg"] ?: map["signaling"] ?: map["data"].orEmpty()
                logDiagnostic("<- SIGNALING received from clid=$clid stream=$streamId payloadLength=${payload.length}")
                listener?.onStreamSignaling(Ts6StreamSignaling(streamId, clid, payload))
            }
            "notifyjoinstreamrequest" -> {
                val streamId = map["id"] ?: map["streamid"].orEmpty()
                val clid = map["clid"]?.toIntOrNull() ?: event.invokerId
                logDiagnostic("<- JOIN REQUEST from clid=$clid for stream=$streamId")
                listener?.onStreamJoinRequested(streamId, clid)
            }
            "notifyrespondjoinstreamrequest" -> {
                val streamId = map["id"] ?: map["streamid"].orEmpty()
                val clid = map["clid"]?.toIntOrNull() ?: event.invokerId
                val decision = map["decision"] ?: map["status"]
                val offer = map["offer"]
                logDiagnostic("<- JOIN RESPONSE from clid=$clid for stream=$streamId decision=$decision offerLength=${offer?.length}")
                if (!offer.isNullOrBlank()) {
                    listener?.onStreamSignaling(Ts6StreamSignaling(streamId, clid, offer))
                }
            }
            "notifystreamclientjoined" -> {
                val streamId = map["id"] ?: map["streamid"].orEmpty()
                val clid = map["clid"]?.toIntOrNull() ?: event.invokerId
                logDiagnostic("<- CLIENT JOINED: clid=$clid stream=$streamId")
                listener?.onStreamClientJoined(streamId, clid)
            }
            "notifystreamclientleft" -> {
                val streamId = map["id"] ?: map["streamid"].orEmpty()
                val clid = map["clid"]?.toIntOrNull() ?: event.invokerId
                logDiagnostic("<- CLIENT LEFT: clid=$clid stream=$streamId")
                listener?.onStreamClientLeft(streamId, clid)
            }
            "notifyclientinfo" -> {
                val clid = map.intValue("clid") ?: event.invokerId
                if (clid > 0) mergeClientInfo(clid, map, client, token)
            }
        }
    }

    private fun mergeClientInfo(
        clientId: Int,
        map: Map<String, String>,
        client: LocalTeamspeakClientSocket,
        token: Long,
    ) {
        snapshotStore.updateParticipant(clientId) { it.withUpdates(map) }
        publishSnapshotWhenConnected(client, token)
    }

    private fun notifyDisconnectedOnce(
        client: LocalTeamspeakClientSocket,
        token: Long,
        reason: String,
        retryable: Boolean,
    ) {
        if (token != generation.get()) return
        val previous = disconnectedToken.getAndSet(token)
        if (previous == token) return
        if (socket === client) socket = null
        runCatching { client.close() }
        snapshotStore.clear()
        listener?.onSnapshotChanged(SessionSnapshot.Empty)
        emitStatus(
            token,
            ConnectionStatus(
                ConnectionPhase.DISCONNECTED,
                reason,
                retryable = retryable,
            ),
        )
    }

    private fun publishSnapshotWhenConnected(client: LocalTeamspeakClientSocket, token: Long) {
        if (client.isConnected) publishSnapshot(token)
    }

    private fun publishSnapshot(token: Long) {
        if (token != generation.get()) return
        val ownClientId = socket?.takeIf { it.isConnected }?.clientId
        listener?.onSnapshotChanged(snapshotStore.snapshot().copy(ownClientId = ownClientId))
    }

    private fun emitStatus(token: Long, status: ConnectionStatus) {
        if (token == generation.get()) listener?.onStatusChanged(status)
    }

    private fun forwardVoicePacket(packet: PacketBody0Voice, token: Long) {
        forwardVoiceFrame(
            clientId = packet.clientId,
            packetId = packet.packetId,
            codecType = packet.codecType,
            codecData = packet.codecData,
            isWhisper = false,
            token = token,
        )
    }

    private fun forwardWhisperPacket(packet: PacketBody1VoiceWhisper, token: Long) {
        forwardVoiceFrame(
            clientId = packet.clientId,
            packetId = packet.packetId,
            codecType = packet.codecType,
            codecData = packet.codecData,
            isWhisper = true,
            token = token,
        )
    }

    private fun forwardVoiceFrame(
        clientId: Int,
        packetId: Int,
        codecType: CodecType,
        codecData: ByteArray,
        isWhisper: Boolean,
        token: Long,
    ) {
        if (token != generation.get()) return
        val codec = when (codecType) {
            CodecType.OPUS_VOICE -> VoiceCodec.OPUS_VOICE
            CodecType.OPUS_MUSIC -> VoiceCodec.OPUS_MUSIC
            else -> return
        }
        listener?.onVoiceFrame(
            VoiceFrame(
                clientId = clientId,
                packetId = packetId,
                codec = codec,
                encodedData = codecData.copyOf(),
                isWhisper = isWhisper,
            ),
        )
    }

    private fun disconnectQuietly() {
        val current = socket ?: return
        runCatching { current.disconnect("Replacing connection") }
        runCatching { current.close() }
        if (socket === current) socket = null
    }

    private fun EncodedVoiceSource.toMicrophone(): Microphone = object : Microphone {
        override fun isReady(): Boolean = runCatching { this@toMicrophone.isReady() }
            .getOrDefault(false)

        override fun getCodec(): CodecType = CodecType.OPUS_VOICE

        override fun provide(): ByteArray = runCatching { this@toMicrophone.pollEncodedFrame() }
            .getOrNull()
            ?: EMPTY_AUDIO_FRAME
    }

    private fun Map<String, String>.toChannel(id: Int) = Ts3Channel(
        id = id,
        parentId = intValue("pid") ?: intValue("cpid") ?: 0,
        orderAfterId = intValue("channel_order") ?: 0,
        name = get("channel_name").orEmpty(),
        clientCount = 0,
        hasPassword = booleanValue("channel_flag_password") ?: false,
        isDefault = booleanValue("channel_flag_default") ?: false,
        isSubscribed = booleanValue("channel_flag_are_subscribed") ?: false,
        neededTalkPower = intValue("channel_needed_talk_power") ?: 0,
        topic = get("channel_topic").orEmpty(),
    )

    private fun ClientJoinEvent.toParticipant() = Ts3Participant(
        id = clientId,
        channelId = clientTargetId,
        nickname = clientNickname,
        isTalking = isClientTalking,
        isInputMuted = isClientInputMuted,
        isOutputMuted = isClientOutputMuted,
        uniqueIdentifier = uniqueClientIdentifier,
        isAway = isClientAway,
        awayMessage = clientAwayMessage.orEmpty(),
        serverGroupIds = parseGroupIds(clientServerGroups),
        channelGroupId = clientChannelGroupId,
        databaseId = clientDatabaseId,
        talkPower = clientTalkPower,
        isPrioritySpeaker = isClientPrioritySpeaker,
        isChannelCommander = isClientChannelCommander,
        countryCode = clientCountry.orEmpty(),
        description = clientDescription.orEmpty(),
    )

    private fun Ts3Channel.withUpdates(values: Map<String, String>) = copy(
        parentId = values.intValue("pid") ?: values.intValue("cpid") ?: parentId,
        orderAfterId = values.intValue("channel_order") ?: orderAfterId,
        name = values["channel_name"] ?: name,
        hasPassword = values.booleanValue("channel_flag_password") ?: hasPassword,
        isDefault = values.booleanValue("channel_flag_default") ?: isDefault,
        isSubscribed = values.booleanValue("channel_flag_are_subscribed") ?: isSubscribed,
        neededTalkPower = values.intValue("channel_needed_talk_power") ?: neededTalkPower,
        topic = values["channel_topic"] ?: topic,
    )

    private fun Ts3Participant.withUpdates(values: Map<String, String>) = copy(
        nickname = values["client_nickname"] ?: nickname,
        uniqueIdentifier = values["client_unique_identifier"] ?: uniqueIdentifier,
        isTalking = values.booleanValue("client_flag_talking")
            ?: values.booleanValue("status")
            ?: isTalking,
        isInputMuted = values.booleanValue("client_input_muted") ?: isInputMuted,
        isOutputMuted = values.booleanValue("client_output_muted") ?: isOutputMuted,
        isAway = values.booleanValue("client_away") ?: isAway,
        awayMessage = values["client_away_message"] ?: awayMessage,
        serverGroupIds = values["client_servergroups"]?.let(::parseGroupIds) ?: serverGroupIds,
        channelGroupId = values.intValue("client_channel_group_id") ?: channelGroupId,
        databaseId = values.intValue("client_database_id") ?: databaseId,
        talkPower = values.intValue("client_talk_power") ?: talkPower,
        isPrioritySpeaker = values.booleanValue("client_is_priority_speaker") ?: isPrioritySpeaker,
        isChannelCommander = values.booleanValue("client_is_channel_commander") ?: isChannelCommander,
        countryCode = values["client_country"] ?: countryCode,
        description = values["client_description"] ?: description,
        platform = values["client_platform"] ?: platform,
        version = values["client_version"] ?: version,
        totalConnections = values.intValue("client_totalconnections") ?: totalConnections,
    )

    private fun parseGroupIds(raw: String?): List<Int> = raw
        .orEmpty()
        .split(',')
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it > 0 }
        .distinct()

    private fun Map<String, String>.intValue(key: String): Int? = get(key)?.toIntOrNull()

    private fun Map<String, String>.booleanValue(key: String): Boolean? = get(key)?.let { it == "1" }

    private fun Throwable.conciseMessage(): String {
        var cursor: Throwable? = this
        while (cursor != null) {
            cursor.message?.takeIf(String::isNotBlank)?.let { return it.take(180) }
            cursor = cursor.cause
        }
        return this::class.java.simpleName
    }

    private fun Throwable.withNetworkDiagnostics(client: LocalTeamspeakClientSocket): Throwable {
        if (this !is TimeoutException) return this

        val sentPackets = PacketKind.entries.sumOf { client.getStatistics(it).sentPackets }
        val receivedPackets = PacketKind.entries.sumOf { client.getStatistics(it).receivedPackets }
        val detail = if (receivedPackets == 0) {
            "the server sent no TeamSpeak response"
        } else {
            "sent $sentPackets and received $receivedPackets UDP packets before the handshake stalled"
        }
        return IOException("TeamSpeak handshake timed out: $detail", this)
    }

    private fun logDiagnostic(message: String) {
        System.err.println("TS3_DIAG: $message")
    }

    private fun logFailure(stage: String, error: Throwable) {
        System.err.println("TS3_DIAG: $stage: ${error.conciseMessage()}")
        error.printStackTrace(System.err)
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000L
        const val HEARTBEAT_TIMEOUT_MS = 12_000L
        const val REGULAR_CLIENT_TYPE = 0
        val TERMINAL_DISCONNECT_REASONS = setOf(4, 5, 6)
        val EMPTY_AUDIO_FRAME = ByteArray(0)
        val pingsField = runCatching {
            AbstractTeamspeakClientSocket::class.java.getDeclaredField("pings").apply {
                isAccessible = true
            }
        }.getOrNull()
        val lastResponseField = runCatching {
            AbstractTeamspeakClientSocket::class.java.getDeclaredField("lastResponse").apply {
                isAccessible = true
            }
        }.getOrNull()
    }
}

internal data class ConnectionHealthResult(
    val isHealthy: Boolean,
    val reason: String? = null,
)

internal fun evaluateConnectionHealth(
    isConnected: Boolean,
    lastResponseMs: Long?,
    nowMs: Long,
    heartbeatTimeoutMs: Long = 12_000L,
): ConnectionHealthResult {
    if (!isConnected) {
        return ConnectionHealthResult(isHealthy = false, reason = "Connection lost")
    }
    if (lastResponseMs != null && lastResponseMs > 0L && (nowMs - lastResponseMs) >= heartbeatTimeoutMs) {
        return ConnectionHealthResult(isHealthy = false, reason = "Connection timed out")
    }
    return ConnectionHealthResult(isHealthy = true)
}

private fun Throwable.isTransportFailure(): Boolean {
    var cursor: Throwable? = this
    val visited = mutableSetOf<Throwable>()
    while (cursor != null && visited.add(cursor)) {
        if (cursor is CommandException) return false
        if (cursor is IOException || cursor is TimeoutException) return true
        cursor = cursor.cause
    }
    return false
}

private const val MAX_PING_SECONDS = 9.999

internal fun isTransientHandshakeDecryptError(
    error: Throwable,
    connectionState: ClientConnectionState?,
): Boolean {
    if (connectionState == ClientConnectionState.CONNECTED) return false
    val msg = error.message.orEmpty()
    if (!msg.startsWith("Problem reading ")) return false
    var cursor: Throwable? = error
    while (cursor != null) {
        if (cursor is InvalidCipherTextException) return true
        cursor = cursor.cause
    }
    return false
}

internal fun rawSecondsToPingMs(
    rawSeconds: Double?,
    noSampleSentinel: Double = AbstractTeamspeakClientSocket.TIMEOUT.toDouble(),
): Int {
    if (rawSeconds == null || !rawSeconds.isFinite()) return -1
    if (rawSeconds < 0.0 || rawSeconds >= noSampleSentinel || rawSeconds > MAX_PING_SECONDS) {
        return -1
    }
    return (rawSeconds * 1000.0).roundToInt().coerceIn(0, 9999)
}
