package io.github.mewshiam.starclient.app.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.view.OrientationEventListener
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.mewshiam.starclient.app.MainActivity
import io.github.mewshiam.starclient.app.R
import io.github.mewshiam.starclient.app.data.AppPreferences
import io.github.mewshiam.starclient.app.data.UserPreferences
import io.github.mewshiam.starclient.app.identity.IdentityVault
import io.github.mewshiam.starclient.app.overlay.VoiceOverlayController
import io.github.mewshiam.starclient.app.overlay.shouldShowVoiceOverlay
import io.github.mewshiam.starclient.app.video.WebRtcManager
import io.github.mewshiam.starclient.audio.opus.AudioDeviceRouter
import io.github.mewshiam.starclient.audio.opus.OpusAudioPlayer
import io.github.mewshiam.starclient.audio.opus.OpusMicrophoneCapture
import io.github.mewshiam.starclient.audio.opus.SystemAudioCapture
import io.github.mewshiam.starclient.audio.opus.AudioRoutingState
import io.github.mewshiam.starclient.audio.opus.SuppressionMode
import io.github.mewshiam.starclient.protocol.ChatMessage
import io.github.mewshiam.starclient.protocol.ChatTarget
import io.github.mewshiam.starclient.protocol.ConnectionPhase
import io.github.mewshiam.starclient.protocol.ConnectionStatus
import io.github.mewshiam.starclient.protocol.PokeNotification
import io.github.mewshiam.starclient.protocol.ServerConfig
import io.github.mewshiam.starclient.protocol.SessionSnapshot
import io.github.mewshiam.starclient.protocol.StreamPreset
import io.github.mewshiam.starclient.protocol.StreamType
import io.github.mewshiam.starclient.protocol.Ts3SessionClient
import io.github.mewshiam.starclient.protocol.Ts3SessionListener
import io.github.mewshiam.starclient.protocol.Ts3jSessionClient
import io.github.mewshiam.starclient.protocol.Ts6StreamInfo
import io.github.mewshiam.starclient.protocol.Ts6StreamSignaling
import io.github.mewshiam.starclient.protocol.VoiceFrame
import io.github.mewshiam.starclient.protocol.isRetryableConnectionFailure
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean

class TeamSpeakService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionMutex = Mutex()
    private val transmitMutex = Mutex()
    private val reconnectPolicy = ReconnectPolicy()
    private val pushToTalkPressed = AtomicBoolean(false)
    private val mutableState = MutableStateFlow(TeamSpeakServiceState())
    private val networkAvailable = MutableStateFlow(false)
    private val suppressionModePreferenceReady = CompletableDeferred<Unit>()
    private val suppressionModePreferenceState = SuppressionModePreferenceState()
    private val state = mutableState.asStateFlow()
    private val binder = SessionBinder()
    private val pendingChatLock = Any()
    private val pendingOutgoingChats = ArrayDeque<PendingOutgoingChat>()

    private lateinit var identityVault: IdentityVault
    private lateinit var audioPreferences: AudioPreferences
    private lateinit var appPreferences: AppPreferences
    private lateinit var audioPlayer: OpusAudioPlayer
    private lateinit var microphone: OpusMicrophoneCapture
    private lateinit var audioRouter: AudioDeviceRouter
    private lateinit var connectivityManager: ConnectivityManager
    private lateinit var webRtcManager: WebRtcManager

    @Volatile
    private var session: Ts3SessionClient? = null

    @Volatile
    private var activeListener: SessionListener? = null

    @Volatile
    private var connectionEpoch = 0L

    @Volatile
    private var connectedOnce = false

    @Volatile
    private var userDisconnectRequested = true

    @Volatile
    private var restorePending = false

    private var desiredConfig: ServerConfig? = null
    private var identityMaterial: String? = null
    private var lastChannel: ChannelTarget? = null
    private var reconnectAttempt = 0
    private var connectionJob: Job? = null
    private var reconnectJob: Job? = null
    private var stableConnectionJob: Job? = null
    private var diagnosticsJob: Job? = null
    private var speakerExpiryJob: Job? = null
    private val speakerTracker = SpeakerActivityTracker()
    private val queriedStreamClientIds = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private var orientationListener: OrientationEventListener? = null
    private var systemAudioCapture: SystemAudioCapture? = null
    private var lastScreenOrientation = -1
    private var overlayController: VoiceOverlayController? = null

    @Volatile
    private var overlayEnabled = false

    @Volatile
    private var overlayOnlyInBackground = true

    @Volatile
    private var overlayShowPttButton = true

    @Volatile
    private var overlayOpacity = UserPreferences.DEFAULT_OVERLAY_OPACITY

    @Volatile
    private var isAppInForeground = false

    @Volatile
    private var isInPip = false

    @Volatile
    private var appliedInitialPreferences = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            updateNetworkAvailability(true)
        }

        override fun onLost(network: Network) {
            updateNetworkAvailability(hasUsableNetwork())
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            updateNetworkAvailability(
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        identityVault = IdentityVault(applicationContext)
        audioPreferences = AudioPreferences(applicationContext)
        appPreferences = AppPreferences(applicationContext)
        audioPlayer = OpusAudioPlayer(applicationContext)
        microphone = OpusMicrophoneCapture(applicationContext, ::onMicrophoneFailure)
        microphone.onInputTelemetry = { level, vadOpen ->
            mutableState.update { current ->
                current.copy(micInputLevel = level, isVadGateOpen = vadOpen)
            }
        }
        audioRouter = AudioDeviceRouter(applicationContext, ::onAudioRoutingChanged)
        webRtcManager = WebRtcManager(
            context = applicationContext,
            sendSignalingCallback = { targetClientId, streamId, payload ->
                serviceScope.launch {
                    try {
                        session?.sendStreamSignaling(targetClientId, streamId, payload)
                    } catch (error: Throwable) {
                        System.err.println("TS3_VIDEO: signaling send failed: ${error.message}")
                    }
                }
            },
            respondJoinStreamCallback = { targetClientId, streamId, offer ->
                serviceScope.launch {
                    try {
                        session?.respondJoinStreamRequest(targetClientId, streamId, allow = true, offer = offer)
                    } catch (error: Throwable) {
                        System.err.println("TS3_VIDEO: respondJoinStreamRequest failed: ${error.message}")
                    }
                }
            },
        )
        webRtcManager.onBroadcastStoppedCallback = {
            serviceScope.launch {
                stopScreenBroadcast()
            }
        }
        serviceScope.launch {
            webRtcManager.isFrontCamera.collect { isFront ->
                mutableState.update { it.copy(isFrontCamera = isFront) }
            }
        }
        serviceScope.launch {
            val persistedValue = runCatching { audioPreferences.readSuppressionMode() }
                .getOrElse { error ->
                    System.err.println(
                        "TS3_AUDIO: failed to resolve suppression mode; " +
                            "using default: ${error.message}",
                    )
                    AudioPreferences.DEFAULT_SUPPRESSION_MODE
                }
            val mode = suppressionModePreferenceState.restore(persistedValue)
            microphone.setSuppressionMode(mode)
            mutableState.update { it.copy(suppressionMode = mode) }
            suppressionModePreferenceReady.complete(Unit)
        }
        overlayController = VoiceOverlayController(
            context = this,
            callbacks = object : VoiceOverlayController.Callbacks {
                override fun onPushToTalkChanged(pressed: Boolean) {
                    if (pressed && !hasMicrophonePermission()) {
                        mutableState.update {
                            it.copy(microphoneError = getString(R.string.service_mic_permission_denied))
                        }
                        return
                    }
                    setPushToTalkPressed(pressed)
                }

                override fun onToggleMicMute() = toggleMicrophoneMuteFromNotification()

                override fun onToggleDeafen() = togglePlaybackMuteFromNotification()

                override fun onCycleAudioRoute() {
                    val routes = mutableState.value.audioRouting.routes
                    if (routes.size < 2) return
                    val currentId = mutableState.value.audioRouting.selectedRouteId
                    val idx = routes.indexOfFirst { it.id == currentId }
                    val next = routes[(idx + 1) % routes.size]
                    audioRouter.selectRoute(next.id)
                }

                override fun onDisconnect() = requestDisconnect()

                override fun onOpenApp() {
                    runCatching {
                        startActivity(
                            Intent(this@TeamSpeakService, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            },
                        )
                    }.onFailure { error ->
                        Log.w(TAG, "Failed to open app from overlay", error)
                    }
                }

                override fun onDismissOverlay() {
                    mutableState.update { it.copy(overlayHiddenForSession = true) }
                }
            },
        )
        serviceScope.launch {
            appPreferences.preferences.collect { prefs ->
                overlayEnabled = prefs.voiceOverlayEnabled
                overlayOnlyInBackground = prefs.overlayOnlyInBackground
                overlayShowPttButton = prefs.overlayShowPttButton
                overlayOpacity = prefs.overlayOpacity
                if (!appliedInitialPreferences) {
                    appliedInitialPreferences = true
                    microphone.vadThreshold = prefs.vadThreshold
                    mutableState.update {
                        it.copy(
                            microphoneMode = prefs.defaultMicMode,
                            vadThreshold = prefs.vadThreshold,
                            currentStreamPreset = prefs.defaultStreamPreset,
                            autoAcceptStreamViewers = prefs.autoAcceptViewersDefault,
                        )
                    }
                }
                reconcileOverlay(mutableState.value)
            }
        }
        serviceScope.launch {
            state.collect { latest ->
                reconcileOverlay(latest)
            }
        }
        connectivityManager = getSystemService(ConnectivityManager::class.java)
        networkAvailable.value = hasUsableNetwork()
        connectivityManager.registerDefaultNetworkCallback(networkCallback)
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CONNECT -> {
                val config = intent.toServerConfig() ?: return START_NOT_STICKY
                startForegroundWithTypes(
                    buildNotification(
                        host = config.displayName.trim().ifBlank { config.host },
                        status = ConnectionStatus(ConnectionPhase.CONNECTING),
                    ),
                    includeMicrophone = false,
                )
                beginConnection(config)
            }

            ACTION_DISCONNECT -> requestDisconnect()
            ACTION_STOP_BROADCAST -> stopBroadcast()
            ACTION_TOGGLE_MUTE -> toggleMicrophoneMuteFromNotification()
            ACTION_TOGGLE_DEAFEN -> togglePlaybackMuteFromNotification()
            ACTION_TOGGLE_OVERLAY -> mutableState.update {
                it.copy(overlayHiddenForSession = !it.overlayHiddenForSession)
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        connectionEpoch++
        userDisconnectRequested = true
        activeListener = null
        overlayController?.destroy()
        overlayController = null
        connectionJob?.cancel()
        reconnectJob?.cancel()
        stableConnectionJob?.cancel()
        diagnosticsJob?.cancel()
        speakerExpiryJob?.cancel()
        speakerTracker.clear()
        session?.close()
        session = null
        pushToTalkPressed.set(false)
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
        microphone.close()
        audioPlayer.close()
        audioRouter.close()
        runCatching { webRtcManager.close() }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun beginConnection(config: ServerConfig) {
        connectionEpoch++
        val epoch = connectionEpoch
        userDisconnectRequested = false
        connectedOnce = false
        reconnectAttempt = 0
        desiredConfig = config
        identityMaterial = null
        lastChannel = null
        restorePending = false
        activeListener = null
        stableConnectionJob?.cancel()
        diagnosticsJob?.cancel()
        speakerExpiryJob?.cancel()
        speakerTracker.clear()
        reconnectJob?.cancel()
        connectionJob?.cancel()

        val selectedMicrophoneMode = mutableState.value.microphoneMode
        val selectedPlaybackMuted = mutableState.value.playbackMuted
        audioPlayer.replaceParticipantGains(emptyMap())
        pushToTalkPressed.set(false)
        mutableState.update { current ->
            TeamSpeakServiceState(
                status = ConnectionStatus(ConnectionPhase.CONNECTING),
                serverLabel = config.displayName.trim().ifBlank {
                    if (config.port == null || config.port == 9987) config.host else "${config.host}:${config.port}"
                },
                microphoneMode = selectedMicrophoneMode,
                suppressionMode = suppressionModePreferenceState.current(),
                playbackMuted = selectedPlaybackMuted,
                audioRouting = current.audioRouting,
            )
        }
        if (session != null) session?.close()

        // Limpar peer connections remotas da sessão anterior (viewers e streams assistidos).
        // Necessário para evitar que conexões zumbis bloqueiem novos join requests após reconexão.
        webRtcManager.resetViewerState()

        connectionJob = serviceScope.launch {
            suppressionModePreferenceReady.await()
            transmitMutex.withLock { stopMicrophoneLocked() }
            when (val result = performConnectionAttempt(config, epoch, reconnecting = false)) {
                AttemptResult.Success,
                AttemptResult.Stale,
                -> Unit

                is AttemptResult.Failed -> {
                    if (connectedOnce && result.retryable) {
                        launchReconnect(result.status, epoch)
                    } else {
                        finishTerminalFailure(result.status, epoch)
                    }
                }
            }
        }
    }

    private suspend fun performConnectionAttempt(
        config: ServerConfig,
        epoch: Long,
        reconnecting: Boolean,
    ): AttemptResult = sessionMutex.withLock {
        if (!isEpochActive(epoch)) return@withLock AttemptResult.Stale

        activeListener = null
        session?.close()
        session = null

        try {
            audioRouter.start()
            val identity = identityMaterial ?: identityVault.getOrCreate().also {
                identityMaterial = it
            }
            mutableState.update { it.copy(identityReady = true) }

            audioPlayer.setMuted(mutableState.value.playbackMuted)
            audioPlayer.replaceParticipantGains(emptyMap())
            audioPlayer.start()

            val newSession = Ts3jSessionClient { currentNetworkDnsServers() }
            val listener = SessionListener(epoch, reconnecting)
            activeListener = listener
            session = newSession
            newSession.setVoiceSource(microphone)
            newSession.connect(config, identity, listener)
            if (!isListenerActive(listener)) {
                newSession.close()
                if (session === newSession) session = null
                return@withLock if (isEpochActive(epoch)) {
                    val status = mutableState.value.status
                    AttemptResult.Failed(status, status.retryable)
                } else {
                    AttemptResult.Stale
                }
            }
            if (mutableState.value.status.phase == ConnectionPhase.CONNECTED) {
                AttemptResult.Success
            } else {
                val status = mutableState.value.status
                AttemptResult.Failed(status, status.retryable && reconnecting)
            }
        } catch (error: Throwable) {
            val failedSession = session
            activeListener = null
            failedSession?.close()
            if (session === failedSession) session = null
            if (!isEpochActive(epoch)) return@withLock AttemptResult.Stale

            val status = ConnectionStatus(
                ConnectionPhase.ERROR,
                getString(R.string.service_connection_failed, error.conciseMessage()),
                retryable = error.isRetryableConnectionFailure(),
            )
            mutableState.update { current ->
                current.copy(
                    status = if (reconnecting) {
                        ConnectionStatus(
                            ConnectionPhase.RECONNECTING,
                            getString(R.string.service_reconnect_failed, status.detail.orEmpty()).trimEnd(':'),
                            retryable = status.retryable,
                        )
                    } else {
                        status
                    },
                    snapshot = SessionSnapshot.Empty,
                )
            }
            AttemptResult.Failed(status, status.retryable && reconnecting)
        }
    }

    private fun requestDisconnect() {
        userDisconnectRequested = true
        connectionEpoch++
        activeListener = null
        connectionJob?.cancel()
        reconnectJob?.cancel()
        stableConnectionJob?.cancel()
        diagnosticsJob?.cancel()
        speakerExpiryJob?.cancel()
        speakerTracker.clear()
        if (mutableState.value.status.phase in interruptibleConnectionPhases) {
            session?.close()
        }
        serviceScope.launch { disconnect(userInitiated = true) }
    }

    private suspend fun disconnect(userInitiated: Boolean) = sessionMutex.withLock {
        pushToTalkPressed.set(false)
        transmitMutex.withLock { stopMicrophoneLocked() }
        try {
            session?.disconnect(if (userInitiated) "Disconnected by user" else "Service stopped")
        } finally {
            session?.close()
            session = null
            activeListener = null
            audioPlayer.stop()
            audioPlayer.setMuted(false)
            audioRouter.stop()
            mutableState.update { current ->
                TeamSpeakServiceState(
                suppressionMode = suppressionModePreferenceState.current(),
                )
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            if (userInitiated) stopSelf()
        }
    }

    private inner class SessionListener(
        val epoch: Long,
        private val reconnecting: Boolean,
    ) : Ts3SessionListener {
        @Volatile
        var connected = false

        override fun onStatusChanged(status: ConnectionStatus) {
            if (!isListenerActive(this)) return
            when (status.phase) {
                ConnectionPhase.CONNECTING -> {
                    if (!reconnecting) mutableState.update { it.copy(status = status) }
                }

                ConnectionPhase.CONNECTED -> {
                    connected = true
                    onSessionConnected(this)
                }

                ConnectionPhase.DISCONNECTED,
                ConnectionPhase.ERROR,
                -> {
                    if (connected) {
                        onEstablishedSessionEnded(this, status)
                    } else {
                        mutableState.update { current ->
                            current.copy(
                                status = status,
                                snapshot = SessionSnapshot.Empty,
                                isTransmitting = false,
                            )
                        }
                    }
                }

                ConnectionPhase.DISCONNECTING -> {
                    mutableState.update { it.copy(status = status) }
                    updateNotification()
                }

                ConnectionPhase.RECONNECTING -> Unit
            }
        }

        override fun onSnapshotChanged(snapshot: SessionSnapshot) {
            if (!isListenerActive(this)) return
            mutableState.update { it.copy(snapshot = snapshot) }
            applyParticipantAudioSettings(snapshot)
            if (connected && !restorePending) {
                snapshot.currentChannelId?.let { channelId ->
                    if (lastChannel?.id != channelId) lastChannel = ChannelTarget(channelId, "")
                }
            }
            updateNotification()

            val ownClientId = snapshot.ownClientId
            val currentParticipantIds = snapshot.participants.map { it.id }.toSet()
            speakerTracker.retainParticipants(currentParticipantIds)?.let { activeIds ->
                mutableState.update { it.copy(activeSpeakerIds = activeIds) }
            }
            queriedStreamClientIds.retainAll(currentParticipantIds)
            for (p in snapshot.participants) {
                if (p.id != ownClientId && queriedStreamClientIds.add(p.id)) {
                    session?.requestStreamInfo(p.id)
                }
            }
        }

        override fun onVoiceFrame(frame: VoiceFrame) {
            if (!isListenerActive(this) || !connected) return
            speakerTracker.recordFrame(frame.clientId, frame.encodedData.isNotEmpty())?.let { activeIds ->
                mutableState.update { it.copy(activeSpeakerIds = activeIds) }
            }
            if (!speakerTracker.isEmpty()) ensureSpeakerExpiryRunning()
            audioPlayer.submit(frame)
        }

        override fun onChatMessage(message: ChatMessage) {
            if (!isListenerActive(this)) return
            if (message.isOwn) {
                val echoedOwn = synchronized(pendingChatLock) {
                    consumeMatchingOutgoingEchoLocked(message, System.currentTimeMillis())
                }
                if (echoedOwn) return
            }
            mutableState.update { current ->
                val updatedMessages = (current.chatMessages + message).takeLast(MAX_CHAT_HISTORY)
                val addServerUnread = if (!message.isOwn && message.target == ChatTarget.SERVER) 1 else 0
                val addChannelUnread = if (!message.isOwn && message.target == ChatTarget.CHANNEL) 1 else 0
                val updatedPrivateUnread = if (!message.isOwn && message.target == ChatTarget.PRIVATE) {
                    val map = current.unreadPrivatePeers.toMutableMap()
                    map[message.senderId] = (map[message.senderId] ?: 0) + 1
                    map
                } else {
                    current.unreadPrivatePeers
                }
                current.copy(
                    chatMessages = updatedMessages,
                    unreadServerChat = current.unreadServerChat + addServerUnread,
                    unreadChannelChat = current.unreadChannelChat + addChannelUnread,
                    unreadPrivatePeers = updatedPrivateUnread,
                )
            }
        }

        override fun onPokeReceived(poke: PokeNotification) {
            if (!isListenerActive(this)) return
            mutableState.update { current ->
                current.copy(pendingPokes = (current.pendingPokes + poke).takeLast(10))
            }
        }

        override fun onStreamStarted(stream: Ts6StreamInfo) {
            if (!isListenerActive(this)) return
            val ownClientId = mutableState.value.snapshot.ownClientId
            if (ownClientId != null && stream.clientId == ownClientId) {
                webRtcManager.updateBroadcastStreamId(stream.streamId)
                mutableState.update {
                    it.copy(
                        isBroadcastingCamera = stream.type == StreamType.CAMERA,
                        isBroadcastingScreen = stream.type == StreamType.SCREEN || stream.type == StreamType.WINDOW,
                        activeBroadcastStreamId = stream.streamId,
                    )
                }
            }
        }

        override fun onStreamStopped(streamId: String, clientId: Int) {
            if (!isListenerActive(this)) return
            if (mutableState.value.watchingStreams.any { it.streamId == streamId } || mutableState.value.watchingStreamId == streamId) {
                stopWatchingStream(streamId)
            }
        }

        override fun onStreamSignaling(signaling: Ts6StreamSignaling) {
            if (!isListenerActive(this)) return
            webRtcManager.handleRemoteSignaling(signaling.senderClientId, signaling.streamId, signaling.payload)
        }

        override fun onStreamJoinRequested(streamId: String, remoteClientId: Int) {
            if (!isListenerActive(this)) return
            // Usar o estado do serviço (atualizado pelo notifystreamstarted do servidor) em vez de
            // webRtcManager.isBroadcasting, que só é setado depois do startCameraBroadcast() completar.
            // A corrida entre o servidor notificando o PC e o celular completar o setup causava rejeição
            // da 1ª tentativa de join, pois isBroadcasting ainda era false naquele momento.
            val currentlyBroadcasting = mutableState.value.isBroadcastingCamera ||
                mutableState.value.isBroadcastingScreen ||
                webRtcManager.isBroadcasting.value
            if (!currentlyBroadcasting) {
                serviceScope.launch {
                    sessionMutex.withLock {
                        runCatching {
                            session?.respondJoinStreamRequest(remoteClientId, streamId, allow = false)
                        }
                    }
                }
                return
            }
            val nickname = mutableState.value.snapshot.participants
                .firstOrNull { it.id == remoteClientId }?.nickname ?: getString(R.string.service_client_fallback, remoteClientId)
            val viewer = StreamViewer(remoteClientId, nickname, streamId)

            if (mutableState.value.autoAcceptStreamViewers) {
                acceptViewerRequest(viewer)
            } else {
                mutableState.update { current ->
                    if (current.pendingViewerRequests.none { it.clientId == remoteClientId }) {
                        current.copy(pendingViewerRequests = current.pendingViewerRequests + viewer)
                    } else current
                }
            }
        }

        override fun onStreamClientJoined(streamId: String, clientId: Int) {
            if (!isListenerActive(this)) return
            val nickname = mutableState.value.snapshot.participants
                .firstOrNull { it.id == clientId }?.nickname ?: getString(R.string.service_client_fallback, clientId)
            val viewer = StreamViewer(clientId, nickname, streamId)
            mutableState.update { current ->
                if (current.activeViewers.none { it.clientId == clientId }) {
                    current.copy(
                        activeViewers = current.activeViewers + viewer,
                        pendingViewerRequests = current.pendingViewerRequests.filter { it.clientId != clientId },
                    )
                } else current
            }
        }

        override fun onStreamClientLeft(streamId: String, clientId: Int) {
            if (!isListenerActive(this)) return
            webRtcManager.stopViewer(clientId, streamId)
            mutableState.update { current ->
                current.copy(
                    activeViewers = current.activeViewers.filter { it.clientId != clientId },
                    pendingViewerRequests = current.pendingViewerRequests.filter { it.clientId != clientId },
                )
            }
        }
    }

    private fun onSessionConnected(listener: SessionListener) {
        if (!isListenerActive(listener)) return
        connectedOnce = true
        mutableState.update { current ->
            current.copy(
                status = ConnectionStatus(ConnectionPhase.CONNECTED),
                switchingChannelId = null,
                channelError = null,
                rankError = null,
            )
        }
        if (lastChannel == null) {
            mutableState.value.snapshot.currentChannelId?.let {
                lastChannel = ChannelTarget(it, "")
            }
        }
        scheduleStableConnectionReset(listener)
        startDiagnosticsPolling(listener)
        updateNotification()
        reconcileMicrophone()
        restoreLastChannelIfNeeded(listener)
        queriedStreamClientIds.clear()
    }

    private fun startDiagnosticsPolling(listener: SessionListener) {
        diagnosticsJob?.cancel()
        diagnosticsJob = serviceScope.launch {
            while (isListenerActive(listener) && listener.connected) {
                val ts3j = session as? Ts3jSessionClient
                if (ts3j != null) {
                    if (!ts3j.checkConnectionHealth()) break
                    val sample = ts3j.sampleDiagnostics()
                    mutableState.update { it.copy(diagnostics = sample) }
                }
                delay(DIAGNOSTICS_POLL_INTERVAL_MS)
            }
        }
    }

    private fun ensureSpeakerExpiryRunning() {
        if (speakerExpiryJob?.isActive == true) return
        val job = serviceScope.launch {
            while (!speakerTracker.isEmpty()) {
                delay(SPEAKER_POLL_INTERVAL_MS)
                speakerTracker.expire()?.let { activeIds ->
                    mutableState.update { it.copy(activeSpeakerIds = activeIds) }
                }
            }
        }
        speakerExpiryJob = job
        job.invokeOnCompletion {
            if (speakerExpiryJob === job) speakerExpiryJob = null
        }
    }

    private fun onEstablishedSessionEnded(
        listener: SessionListener,
        status: ConnectionStatus,
    ) {
        if (!isListenerActive(listener)) return
        activeListener = null
        stableConnectionJob?.cancel()
        diagnosticsJob?.cancel()
        speakerExpiryJob?.cancel()
        speakerTracker.clear()
        pushToTalkPressed.set(false)
        microphone.stop()
        audioPlayer.stop()

        if (status.retryable && connectedOnce && !userDisconnectRequested) {
            launchReconnect(status, listener.epoch)
        } else {
            serviceScope.launch { finishTerminalFailure(status, listener.epoch) }
        }
    }

    private fun launchReconnect(cause: ConnectionStatus, epoch: Long) {
        if (!isEpochActive(epoch) || userDisconnectRequested) return
        val detail = if (networkAvailable.value) {
            getString(R.string.service_connection_interrupted, cause.detail.orEmpty()).trimEnd(':')
        } else {
            getString(R.string.service_waiting_for_network)
        }
        mutableState.update { current ->
            current.copy(
                status = ConnectionStatus(
                    ConnectionPhase.RECONNECTING,
                    detail,
                    retryable = true,
                ),
                snapshot = SessionSnapshot.Empty,
                activeSpeakerIds = emptySet(),
                isTransmitting = false,
                switchingChannelId = null,
            )
        }
        updateNotification()
        if (reconnectJob?.isActive == true) return

        val job = serviceScope.launch {
            suspendAudioForReconnect()
            reconnectLoop(epoch)
        }
        reconnectJob = job
        job.invokeOnCompletion {
            if (reconnectJob === job) reconnectJob = null
        }
    }

    private suspend fun reconnectLoop(epoch: Long) {
        val config = desiredConfig ?: return
        while (isEpochActive(epoch) && !userDisconnectRequested) {
            if (!networkAvailable.value) {
                mutableState.update { current ->
                    current.copy(
                        status = ConnectionStatus(
                            ConnectionPhase.RECONNECTING,
                            getString(R.string.service_waiting_for_network),
                            retryable = true,
                        ),
                    )
                }
                updateNotification()
                networkAvailable.first { it }
            }
            if (!isEpochActive(epoch) || userDisconnectRequested) return

            val attempt = reconnectAttempt + 1
            val delayMs = reconnectPolicy.delayForAttempt(attempt)
            mutableState.update { current ->
                current.copy(
                    status = ConnectionStatus(
                        ConnectionPhase.RECONNECTING,
                        getString(R.string.service_reconnect_countdown, (delayMs / 1_000).toInt(), attempt),
                        retryable = true,
                    ),
                )
            }
            updateNotification()
            delay(delayMs)
            if (!networkAvailable.value) continue
            if (!isEpochActive(epoch) || userDisconnectRequested) return

            reconnectAttempt = attempt
            mutableState.update { current ->
                current.copy(
                    status = ConnectionStatus(
                        ConnectionPhase.RECONNECTING,
                        getString(R.string.service_reconnect_attempt, attempt),
                        retryable = true,
                    ),
                )
            }
            updateNotification()

            when (val result = performConnectionAttempt(config, epoch, reconnecting = true)) {
                AttemptResult.Success -> return
                AttemptResult.Stale -> return
                is AttemptResult.Failed -> {
                    if (!result.retryable) {
                        finishTerminalFailure(result.status, epoch)
                        return
                    }
                    suspendAudioForReconnect()
                }
            }
        }
    }

    private suspend fun suspendAudioForReconnect() {
        pushToTalkPressed.set(false)
        transmitMutex.withLock { stopMicrophoneLocked() }
        audioPlayer.stop()
    }

    private suspend fun finishTerminalFailure(status: ConnectionStatus, epoch: Long) {
        if (!isEpochActive(epoch)) return
        activeListener = null
        stableConnectionJob?.cancel()
        diagnosticsJob?.cancel()
        sessionMutex.withLock {
            if (!isEpochActive(epoch)) return@withLock
            session?.close()
            session = null
        }
        pushToTalkPressed.set(false)
        transmitMutex.withLock { microphone.stop() }
        audioPlayer.stop()
        audioRouter.stop()
        mutableState.update { current ->
            current.copy(
                status = status.copy(retryable = false),
                snapshot = SessionSnapshot.Empty,
                isTransmitting = false,
                switchingChannelId = null,
            )
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun scheduleStableConnectionReset(listener: SessionListener) {
        stableConnectionJob?.cancel()
        stableConnectionJob = serviceScope.launch {
            delay(STABLE_CONNECTION_MS)
            if (isListenerActive(listener) && listener.connected) reconnectAttempt = 0
        }
    }

    private fun restoreLastChannelIfNeeded(listener: SessionListener) {
        val target = lastChannel ?: return
        if (mutableState.value.snapshot.currentChannelId == target.id) return
        restorePending = true
        mutableState.update { it.copy(switchingChannelId = target.id) }
        serviceScope.launch {
            try {
                sessionMutex.withLock {
                    check(isListenerActive(listener) && listener.connected) { getString(R.string.service_not_connected) }
                    session?.joinChannel(target.id, target.password) ?: error(getString(R.string.service_not_connected))
                }
                mutableState.update {
                    it.copy(switchingChannelId = null, channelError = null)
                }
            } catch (error: Throwable) {
                if (isEpochActive(listener.epoch)) {
                    mutableState.update {
                        it.copy(
                            switchingChannelId = null,
                            channelError = getString(R.string.service_restore_channel_failed, error.conciseMessage()),
                        )
                    }
                }
            } finally {
                restorePending = false
            }
        }
    }

    private fun reconcileOverlay(currentState: TeamSpeakServiceState) {
        val controller = overlayController ?: return
        val canDraw = VoiceOverlayController.canDrawOverlays(this)
        val shouldShow = shouldShowVoiceOverlay(
            phase = currentState.status.phase,
            overlayEnabled = overlayEnabled,
            hasOverlayPermission = canDraw,
            onlyInBackground = overlayOnlyInBackground,
            isAppInForeground = isAppInForeground,
            isInPip = isInPip,
            hiddenForSession = currentState.overlayHiddenForSession,
        )
        if (currentState.overlayVisible != shouldShow) {
            mutableState.update { it.copy(overlayVisible = shouldShow) }
        }
        controller.update(
            shouldShow = shouldShow,
            state = currentState,
            showPttButton = overlayShowPttButton,
            opacity = overlayOpacity,
        )
    }

    private fun isListenerActive(listener: SessionListener): Boolean =
        activeListener === listener && isEpochActive(listener.epoch)

    private fun isEpochActive(epoch: Long): Boolean =
        epoch == connectionEpoch && !userDisconnectRequested

    private fun hasUsableNetwork(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun updateNetworkAvailability(available: Boolean) {
        networkAvailable.value = available
        if (!available && mutableState.value.status.phase == ConnectionPhase.CONNECTED) {
            val staleSession = session
            activeListener?.takeIf { it.connected }?.let { listener ->
                onEstablishedSessionEnded(
                    listener,
                    ConnectionStatus(
                        ConnectionPhase.DISCONNECTED,
                        getString(R.string.service_network_lost),
                        retryable = true,
                    ),
                )
            }
            serviceScope.launch { runCatching { staleSession?.close() } }
        }
        if (!available && mutableState.value.status.phase == ConnectionPhase.RECONNECTING) {
            mutableState.update { current ->
                current.copy(
                    status = ConnectionStatus(
                        ConnectionPhase.RECONNECTING,
                        getString(R.string.service_waiting_for_network),
                        retryable = true,
                    ),
                )
            }
            updateNotification()
        }
    }

    private fun setParticipantMuted(key: String, muted: Boolean) {
        updateParticipantAudioSettings(key) { copy(muted = muted) }
    }

    private fun setParticipantVolume(key: String, volumePercent: Int) {
        updateParticipantAudioSettings(key) {
            copy(volumePercent = volumePercent.coerceIn(0, MAX_PARTICIPANT_VOLUME_PERCENT))
        }
    }

    private inline fun updateParticipantAudioSettings(
        key: String,
        transform: ParticipantAudioSettings.() -> ParticipantAudioSettings,
    ) {
        if (key.isBlank()) return
        mutableState.update { current ->
            val previous = current.participantAudioSettings[key] ?: ParticipantAudioSettings()
            val updated = previous.transform()
            if (updated == previous) return@update current
            val settings = current.participantAudioSettings.toMutableMap()
            if (updated == ParticipantAudioSettings()) {
                settings.remove(key)
            } else {
                settings[key] = updated
            }
            current.copy(participantAudioSettings = settings)
        }
        applyParticipantAudioSettings(mutableState.value.snapshot)
    }

    private fun applyParticipantAudioSettings(snapshot: SessionSnapshot) {
        val settings = mutableState.value.participantAudioSettings
        audioPlayer.replaceParticipantGains(
            snapshot.participants.associate { participant ->
                participant.id to (settings[participant.audioControlKey()]?.gain ?: 1f)
            },
        )
    }

    private fun setMicrophoneMode(mode: MicrophoneMode) {
        if (
            (mode == MicrophoneMode.CONTINUOUS || mode == MicrophoneMode.VOICE_ACTIVITY) &&
            !hasMicrophonePermission()
        ) {
            mutableState.update {
                it.copy(microphoneError = getString(R.string.service_mic_permission_required))
            }
            return
        }
        if (mode != MicrophoneMode.PUSH_TO_TALK) pushToTalkPressed.set(false)
        mutableState.update {
            it.copy(microphoneMode = mode, microphoneError = null)
        }
        reconcileMicrophone()
    }

    private fun setVadThreshold(threshold: Float) {
        val clamped = threshold.coerceIn(0.05f, 0.90f)
        microphone.vadThreshold = clamped
        mutableState.update { it.copy(vadThreshold = clamped) }
    }

    private fun toggleMicrophoneMuteFromNotification() {
        val current = mutableState.value.microphoneMode
        val next = if (current == MicrophoneMode.OFF) {
            MicrophoneMode.VOICE_ACTIVITY
        } else {
            MicrophoneMode.OFF
        }
        if ((next == MicrophoneMode.VOICE_ACTIVITY) && !hasMicrophonePermission()) {
            return
        }
        setMicrophoneMode(next)
    }

    private fun togglePlaybackMuteFromNotification() {
        val next = !mutableState.value.playbackMuted
        audioPlayer.setMuted(next)
        mutableState.update { it.copy(playbackMuted = next) }
        updateNotification()
    }

    private fun setSuppressionMode(mode: SuppressionMode) {
        val current = suppressionModePreferenceState.request(mode)
        microphone.setSuppressionMode(current)
        mutableState.update { it.copy(suppressionMode = current) }
        audioPreferences.setSuppressionMode(current)
    }

    private fun setPushToTalkPressed(pressed: Boolean) {
        if (mutableState.value.microphoneMode != MicrophoneMode.PUSH_TO_TALK) {
            pushToTalkPressed.set(false)
            return
        }
        pushToTalkPressed.set(pressed)
        microphone.isVoiceTransmitting = pressed
        if (!pressed && !mutableState.value.isSharingSystemAudio) {
            mutableState.update { it.copy(isTransmitting = false) }
        } else if (pressed) {
            mutableState.update { it.copy(isTransmitting = true) }
        }
        reconcileMicrophone()
    }

    private fun reconcileMicrophone() {
        serviceScope.launch {
            transmitMutex.withLock {
                if (!shouldCaptureMicrophone()) {
                    stopMicrophoneLocked()
                    return@withLock
                }

                if (!hasMicrophonePermission()) {
                    pushToTalkPressed.set(false)
                    mutableState.update {
                        it.copy(
                            isTransmitting = false,
                            microphoneError = getString(R.string.service_mic_permission_denied),
                        )
                    }
                    return@withLock
                }

                try {
                    val mode = mutableState.value.microphoneMode
                    val isVoiceAllowed = when (mode) {
                        MicrophoneMode.OFF -> false
                        MicrophoneMode.PUSH_TO_TALK -> pushToTalkPressed.get()
                        MicrophoneMode.VOICE_ACTIVITY,
                        MicrophoneMode.CONTINUOUS -> true
                    }
                    microphone.vadEnabled = (mode == MicrophoneMode.VOICE_ACTIVITY)
                    microphone.vadThreshold = mutableState.value.vadThreshold
                    microphone.isVoiceTransmitting = isVoiceAllowed
                    updateForegroundType(includeMicrophone = true)
                    microphone.start()
                    if (!shouldCaptureMicrophone()) {
                        stopMicrophoneLocked()
                    } else {
                        mutableState.update {
                            it.copy(isTransmitting = isVoiceAllowed || it.isSharingSystemAudio, microphoneError = null)
                        }
                        updateNotification()
                    }
                } catch (error: Throwable) {
                    pushToTalkPressed.set(false)
                    microphone.stop()
                    mutableState.update {
                        it.copy(
                            isTransmitting = false,
                            microphoneError = getString(R.string.service_mic_start_failed, error.conciseMessage()),
                        )
                    }
                    updateForegroundType(includeMicrophone = false)
                }
            }
        }
    }

    private fun shouldCaptureMicrophone(): Boolean {
        val current = mutableState.value
        if (current.status.phase != ConnectionPhase.CONNECTED) return false
        if (current.isSharingSystemAudio) return true
        return when (current.microphoneMode) {
            MicrophoneMode.OFF -> false
            MicrophoneMode.PUSH_TO_TALK -> pushToTalkPressed.get()
            MicrophoneMode.VOICE_ACTIVITY,
            MicrophoneMode.CONTINUOUS -> true
        }
    }

    private fun hasMicrophonePermission(): Boolean = ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.RECORD_AUDIO,
    ) == PackageManager.PERMISSION_GRANTED

    private fun stopMicrophoneLocked() {
        microphone.stop()
        mutableState.update { it.copy(isTransmitting = false) }
        updateForegroundType(includeMicrophone = false)
    }

    private fun onMicrophoneFailure(error: Throwable) {
        pushToTalkPressed.set(false)
        mutableState.update {
            it.copy(
                isTransmitting = false,
                microphoneError = getString(R.string.service_mic_failure, error.conciseMessage()),
            )
        }
        serviceScope.launch {
            transmitMutex.withLock { stopMicrophoneLocked() }
        }
    }

    private fun onAudioRoutingChanged(routing: AudioRoutingState) {
        audioPlayer.setPreferredDevice(audioRouter.preferredOutputDevice())
        microphone.setPreferredDevice(audioRouter.preferredInputDevice())
        mutableState.update { it.copy(audioRouting = routing) }
    }

    private fun updateForegroundType(
        includeMicrophone: Boolean,
        includeMediaProjection: Boolean = mutableState.value.isBroadcastingScreen,
    ) {
        val current = mutableState.value
        if (current.status.phase !in foregroundPhases) return
        val host = current.displayServerName.ifBlank { return }
        startForegroundWithTypes(
            notification = buildNotification(
                host = host,
                status = current.status,
                onlineCount = current.snapshot.participants.size,
                microphoneActive = includeMicrophone,
            ),
            includeMicrophone = includeMicrophone,
            includeMediaProjection = includeMediaProjection,
        )
    }

    @SuppressLint("InlinedApi")
    private fun startForegroundWithTypes(
        notification: android.app.Notification,
        includeMicrophone: Boolean,
        includeMediaProjection: Boolean = mutableState.value.isBroadcastingScreen,
    ) {
        val baseTypes = ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC or
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        var types = baseTypes
        if (includeMicrophone) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        if (mutableState.value.isBroadcastingCamera) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        }
        if (includeMediaProjection) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, types)
        } catch (error: SecurityException) {
            if (includeMicrophone) {
                Log.w(TAG, "Microphone foreground type denied; falling back without microphone type", error)
                val fallbackTypes = types and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE.inv()
                runCatching {
                    ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fallbackTypes)
                }.onFailure { fallbackError ->
                    Log.w(TAG, "Fallback startForeground failed", fallbackError)
                }
            } else {
                Log.w(TAG, "startForeground failed with SecurityException", error)
            }
        }
    }

    private fun updateNotification() {
        val current = mutableState.value
        if (current.status.phase !in foregroundPhases) return
        val manager = getSystemService(NotificationManager::class.java)
        val host = current.displayServerName.ifBlank { return }
        manager.notify(
            NOTIFICATION_ID,
            buildNotification(
                host = host,
                status = current.status,
                onlineCount = current.snapshot.participants.size,
                microphoneActive = current.isTransmitting,
            ),
        )
    }

    private fun buildNotification(
        host: String,
        status: ConnectionStatus,
        onlineCount: Int = 0,
        microphoneActive: Boolean = false,
    ): Notification {
        val isBroadcastingScreen = mutableState.value.isBroadcastingScreen
        val isBroadcastingCamera = mutableState.value.isBroadcastingCamera
        val isBroadcasting = isBroadcastingScreen || isBroadcastingCamera

        val contentText = when {
            isBroadcastingScreen -> getString(R.string.notification_streaming_screen, mutableState.value.activeViewers.size)
            isBroadcastingCamera -> getString(R.string.notification_streaming_camera, mutableState.value.activeViewers.size)
            microphoneActive -> getString(R.string.notification_microphone_active, host, onlineCount)
            else -> when (status.phase) {
                ConnectionPhase.CONNECTING -> getString(R.string.notification_connecting, host)
                ConnectionPhase.RECONNECTING -> status.detail
                    ?: getString(R.string.notification_reconnecting, host)
                ConnectionPhase.DISCONNECTING -> getString(R.string.notification_disconnecting, host)
                ConnectionPhase.CONNECTED -> resources.getQuantityString(
                    R.plurals.notification_connected,
                    onlineCount,
                    host,
                    onlineCount,
                )
                ConnectionPhase.DISCONNECTED,
                ConnectionPhase.ERROR -> host
            }
        }

        val builder = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_star)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(contentText)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)

        if (isBroadcasting) {
            builder.addAction(
                0,
                getString(R.string.notification_stop_stream),
                PendingIntent.getService(
                    this,
                    2,
                    Intent(this, TeamSpeakService::class.java).setAction(ACTION_STOP_BROADCAST),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        } else if (status.phase == ConnectionPhase.CONNECTED) {
            builder.addAction(
                0,
                getString(
                    if (mutableState.value.microphoneMode == MicrophoneMode.OFF) {
                        R.string.notification_unmute_mic
                    } else {
                        R.string.notification_mute_mic
                    },
                ),
                PendingIntent.getService(
                    this,
                    3,
                    Intent(this, TeamSpeakService::class.java).setAction(ACTION_TOGGLE_MUTE),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            builder.addAction(
                0,
                getString(
                    if (mutableState.value.playbackMuted) {
                        R.string.notification_undeafen
                    } else {
                        R.string.notification_deafen
                    },
                ),
                PendingIntent.getService(
                    this,
                    4,
                    Intent(this, TeamSpeakService::class.java).setAction(ACTION_TOGGLE_DEAFEN),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }

        builder.addAction(
            0,
            getString(R.string.notification_disconnect),
            PendingIntent.getService(
                this,
                1,
                Intent(this, TeamSpeakService::class.java).setAction(ACTION_DISCONNECT),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )

        return builder.build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
    }

    private fun Intent.toServerConfig(): ServerConfig? {
        val host = getStringExtra(EXTRA_HOST) ?: return null
        val nickname = getStringExtra(EXTRA_NICKNAME) ?: return null
        val port = if (hasExtra(EXTRA_PORT)) {
            getIntExtra(EXTRA_PORT, -1).takeIf { it in 1..65535 }
        } else {
            9987
        }
        return ServerConfig(
            host = host,
            port = port,
            nickname = nickname,
            password = getStringExtra(EXTRA_PASSWORD).orEmpty(),
            displayName = getStringExtra(EXTRA_DISPLAY_NAME).orEmpty(),
        )
    }

    private fun currentNetworkDnsServers(): List<String> = runCatching {
        val network = connectivityManager.activeNetwork ?: return emptyList()
        connectivityManager.getLinkProperties(network)
            ?.dnsServers
            ?.mapNotNull { it.hostAddress }
            .orEmpty()
    }.getOrDefault(emptyList())

    private fun Throwable.conciseMessage(): String {
        var cursor: Throwable? = this
        while (cursor != null) {
            cursor.message?.takeIf(String::isNotBlank)?.let { return it.take(180) }
            cursor = cursor.cause
        }
        return this::class.java.simpleName
    }

    private fun joinChannel(channelId: Int, password: String) {
        val current = mutableState.value
        if (current.status.phase != ConnectionPhase.CONNECTED) return
        if (current.snapshot.currentChannelId == channelId) return
        mutableState.update {
            it.copy(switchingChannelId = channelId, channelError = null)
        }
        serviceScope.launch {
            try {
                sessionMutex.withLock {
                    check(mutableState.value.status.phase == ConnectionPhase.CONNECTED) {
                        getString(R.string.service_not_connected)
                    }
                    session?.joinChannel(channelId, password)
                        ?: error(getString(R.string.service_not_connected))
                }
                lastChannel = ChannelTarget(channelId, password)
                mutableState.update { state ->
                    state.copy(switchingChannelId = null, channelError = null)
                }
            } catch (error: Throwable) {
                mutableState.update { state ->
                    state.copy(
                        switchingChannelId = null,
                        channelError = getString(R.string.service_channel_switch_failed, error.conciseMessage()),
                    )
                }
            }
        }
    }

    private fun subscribeChannel(channelId: Int) {
        if (mutableState.value.status.phase != ConnectionPhase.CONNECTED) return
        mutableState.update { it.copy(channelError = null) }
        serviceScope.launch {
            runCatching {
                sessionMutex.withLock {
                    session?.subscribeChannel(channelId) ?: error(getString(R.string.service_not_connected))
                }
            }.onFailure { error ->
                mutableState.update { state ->
                    state.copy(channelError = getString(R.string.service_channel_subscribe_failed, error.conciseMessage()))
                }
            }
        }
    }

    private fun unsubscribeChannel(channelId: Int) {
        if (mutableState.value.status.phase != ConnectionPhase.CONNECTED) return
        mutableState.update { it.copy(channelError = null) }
        serviceScope.launch {
            runCatching {
                sessionMutex.withLock {
                    session?.unsubscribeChannel(channelId) ?: error(getString(R.string.service_not_connected))
                }
            }.onFailure { error ->
                mutableState.update { state ->
                    state.copy(channelError = getString(R.string.service_channel_subscribe_failed, error.conciseMessage()))
                }
            }
        }
    }

    private fun subscribeAllChannels() {
        if (mutableState.value.status.phase != ConnectionPhase.CONNECTED) return
        mutableState.update { it.copy(channelError = null) }
        serviceScope.launch {
            runCatching {
                sessionMutex.withLock {
                    session?.subscribeAllChannels() ?: error(getString(R.string.service_not_connected))
                }
            }.onFailure { error ->
                mutableState.update { state ->
                    state.copy(channelError = getString(R.string.service_channel_subscribe_failed, error.conciseMessage()))
                }
            }
        }
    }

    private fun updateRank(block: (Ts3SessionClient) -> Unit) {
        if (mutableState.value.status.phase != ConnectionPhase.CONNECTED) return
        mutableState.update { it.copy(rankError = null) }
        serviceScope.launch {
            runCatching {
                sessionMutex.withLock {
                    val activeSession = session ?: error(getString(R.string.service_not_connected))
                    block(activeSession)
                }
            }.onFailure { error ->
                mutableState.update { state ->
                    state.copy(rankError = getString(R.string.service_rank_update_failed, error.conciseMessage()))
                }
            }
        }
    }

    private fun calculateScreenDimensions(maxDimension: Int): Pair<Int, Int> {
        val metrics = resources.displayMetrics
        val rawWidth = metrics.widthPixels
        val rawHeight = metrics.heightPixels

        val maxSide = maxOf(rawWidth, rawHeight)
        val scale = if (maxSide > maxDimension) {
            maxDimension.toFloat() / maxSide
        } else 1.0f

        var captureWidth = ((rawWidth * scale).toInt() / 16) * 16
        var captureHeight = ((rawHeight * scale).toInt() / 16) * 16
        if (captureWidth < 16) captureWidth = 16
        if (captureHeight < 16) captureHeight = 16
        return Pair(captureWidth, captureHeight)
    }

    private fun calculateCameraDimensions(preset: StreamPreset, isPortrait: Boolean): Pair<Int, Int> {
        val (shortSide, longSide) = when (preset) {
            StreamPreset.HIGH_1080P_30 -> Pair(1080, 1920)
            StreamPreset.LOW_480P_30 -> Pair(480, 854)
            else -> Pair(720, 1280)
        }
        return if (isPortrait) Pair(shortSide, longSide) else Pair(longSide, shortSide)
    }

    private fun startCameraBroadcast(preset: StreamPreset = StreamPreset.BALANCED_720P_30) {
        if (mutableState.value.isBroadcastingCamera) return
        if (mutableState.value.isBroadcastingScreen) {
            stopScreenBroadcast()
        }
        serviceScope.launch {
            try {
                webRtcManager.setBroadcastBitrate(preset.bitrateBps)
                val isPortrait = resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
                val dims = calculateCameraDimensions(preset, isPortrait)

                val streamId = sessionMutex.withLock {
                    check(mutableState.value.status.phase == ConnectionPhase.CONNECTED) { getString(R.string.service_not_connected) }
                    session?.startStream(
                        type = StreamType.CAMERA,
                        width = dims.first,
                        height = dims.second,
                        fps = preset.fps,
                        bitrateKbps = preset.bitrateKbps,
                        hasAudio = false,
                    ) ?: error(getString(R.string.service_session_unavailable))
                }
                webRtcManager.startCameraBroadcast(
                    streamId = streamId,
                    width = dims.first,
                    height = dims.second,
                    fps = preset.fps,
                )
                mutableState.update {
                    it.copy(
                        isBroadcastingCamera = true,
                        isBroadcastingScreen = false,
                        currentStreamPreset = preset,
                        activeBroadcastStreamId = streamId,
                    )
                }
                updateForegroundType(includeMicrophone = mutableState.value.isTransmitting)

                orientationListener?.disable()
                lastScreenOrientation = resources.configuration.orientation
                orientationListener = object : OrientationEventListener(this@TeamSpeakService, SensorManager.SENSOR_DELAY_NORMAL) {
                    override fun onOrientationChanged(orientation: Int) {
                        if (orientation == ORIENTATION_UNKNOWN) return
                        val currentConfigOrientation = resources.configuration.orientation
                        if (currentConfigOrientation != lastScreenOrientation) {
                            lastScreenOrientation = currentConfigOrientation
                            val isPortraitNow = currentConfigOrientation != Configuration.ORIENTATION_LANDSCAPE
                            val newDims = calculateCameraDimensions(preset, isPortraitNow)
                            Log.i(TAG, "Camera orientation changed! New format: ${newDims.first}x${newDims.second}")
                            webRtcManager.changeCameraCaptureFormat(newDims.first, newDims.second, preset.fps)
                        }
                    }
                }
                orientationListener?.enable()

                updateNotification()
            } catch (error: Throwable) {
                Log.e(TAG, "TS3_VIDEO: falha ao iniciar transmissão de câmera: ${error.message}", error)
            }
        }
    }

    private fun stopCameraBroadcast() {
        orientationListener?.disable()
        orientationListener = null

        val streamId = mutableState.value.activeBroadcastStreamId
        serviceScope.launch {
            if (streamId != null && mutableState.value.isBroadcastingCamera) {
                sessionMutex.withLock {
                    runCatching { session?.stopStream(streamId) }
                }
            }
        }
        webRtcManager.stopCameraBroadcast()
        mutableState.update {
            it.copy(
                isBroadcastingCamera = false,
                activeBroadcastStreamId = if (it.isBroadcastingScreen) it.activeBroadcastStreamId else null,
                activeViewers = if (it.isBroadcastingScreen) it.activeViewers else emptyList(),
                pendingViewerRequests = if (it.isBroadcastingScreen) it.pendingViewerRequests else emptyList(),
            )
        }
        updateForegroundType(includeMicrophone = mutableState.value.isTransmitting)
        updateNotification()
    }

    private fun startScreenBroadcast(
        resultData: Intent,
        preset: StreamPreset = StreamPreset.BALANCED_720P_30,
        shareAudio: Boolean = false,
    ) {
        if (mutableState.value.isBroadcastingScreen) return
        if (mutableState.value.isBroadcastingCamera) {
            stopCameraBroadcast()
        }
        serviceScope.launch {
            try {
                webRtcManager.setBroadcastBitrate(preset.bitrateBps)
                val dims = calculateScreenDimensions(preset.maxDimension)

                val streamId = sessionMutex.withLock {
                    check(mutableState.value.status.phase == ConnectionPhase.CONNECTED) { getString(R.string.service_not_connected) }
                    session?.startStream(
                        type = StreamType.SCREEN,
                        width = dims.first,
                        height = dims.second,
                        fps = preset.fps,
                        bitrateKbps = preset.bitrateKbps,
                        hasAudio = shareAudio,
                    ) ?: error(getString(R.string.service_session_unavailable))
                }

                mutableState.update {
                    it.copy(
                        isBroadcastingScreen = true,
                        isBroadcastingCamera = false,
                        currentStreamPreset = preset,
                        isSharingSystemAudio = shareAudio,
                        activeBroadcastStreamId = streamId,
                    )
                }
                updateForegroundType(
                    includeMicrophone = mutableState.value.isTransmitting || shareAudio,
                    includeMediaProjection = true,
                )

                webRtcManager.startScreenBroadcast(
                    streamId = streamId,
                    resultData = resultData,
                    width = dims.first,
                    height = dims.second,
                    fps = preset.fps,
                )

                if (shareAudio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val mediaProjection = webRtcManager.getScreenCapturerMediaProjection()
                    if (mediaProjection != null) {
                        val sysCapture = SystemAudioCapture(mediaProjection)
                        sysCapture.start()
                        systemAudioCapture = sysCapture
                        microphone.systemAudioCapture = sysCapture
                        reconcileMicrophone()
                        Log.i(TAG, "Attached SystemAudioCapture to microphone pipeline")
                    } else {
                        Log.w(TAG, "MediaProjection not yet available for system audio capture")
                    }
                }

                orientationListener?.disable()
                lastScreenOrientation = resources.configuration.orientation
                orientationListener = object : OrientationEventListener(this@TeamSpeakService, SensorManager.SENSOR_DELAY_NORMAL) {
                    override fun onOrientationChanged(orientation: Int) {
                        if (orientation == ORIENTATION_UNKNOWN) return
                        val currentConfigOrientation = resources.configuration.orientation
                        if (currentConfigOrientation != lastScreenOrientation) {
                            lastScreenOrientation = currentConfigOrientation
                            val newDims = calculateScreenDimensions(preset.maxDimension)
                            Log.i(TAG, "Screen orientation changed! Updating capture format to ${newDims.first}x${newDims.second}")
                            webRtcManager.changeScreenCaptureFormat(newDims.first, newDims.second, preset.fps)
                        }
                    }
                }
                orientationListener?.enable()

                updateNotification()
            } catch (error: Throwable) {
                Log.e(TAG, "TS3_VIDEO: falha ao iniciar transmissão de tela: ${error.message}", error)
                stopScreenBroadcast()
            }
        }
    }

    private fun stopScreenBroadcast() {
        orientationListener?.disable()
        orientationListener = null

        systemAudioCapture?.stop()
        systemAudioCapture = null
        microphone.systemAudioCapture = null

        val streamId = mutableState.value.activeBroadcastStreamId
        serviceScope.launch {
            if (streamId != null && mutableState.value.isBroadcastingScreen) {
                sessionMutex.withLock {
                    runCatching { session?.stopStream(streamId) }
                }
            }
        }
        webRtcManager.stopScreenBroadcast()
        mutableState.update {
            it.copy(
                isBroadcastingScreen = false,
                isSharingSystemAudio = false,
                activeBroadcastStreamId = if (it.isBroadcastingCamera) it.activeBroadcastStreamId else null,
                activeViewers = if (it.isBroadcastingCamera) it.activeViewers else emptyList(),
                pendingViewerRequests = if (it.isBroadcastingCamera) it.pendingViewerRequests else emptyList(),
            )
        }
        updateForegroundType(
            includeMicrophone = mutableState.value.isTransmitting,
            includeMediaProjection = false,
        )
        reconcileMicrophone()
        updateNotification()
    }

    fun stopBroadcast() {
        if (mutableState.value.isBroadcastingScreen) {
            stopScreenBroadcast()
        }
        if (mutableState.value.isBroadcastingCamera) {
            stopCameraBroadcast()
        }
        updateNotification()
    }

    fun acceptViewerRequest(viewer: StreamViewer) {
        mutableState.update { current ->
            current.copy(
                pendingViewerRequests = current.pendingViewerRequests.filter { it.clientId != viewer.clientId },
                activeViewers = if (current.activeViewers.any { it.clientId == viewer.clientId }) {
                    current.activeViewers
                } else {
                    current.activeViewers + viewer
                },
            )
        }
        webRtcManager.handleJoinRequest(viewer.clientId, viewer.streamId)
    }

    fun rejectViewerRequest(viewer: StreamViewer) {
        mutableState.update { current ->
            current.copy(
                pendingViewerRequests = current.pendingViewerRequests.filter { it.clientId != viewer.clientId },
            )
        }
        serviceScope.launch {
            sessionMutex.withLock {
                runCatching {
                    session?.respondJoinStreamRequest(viewer.clientId, viewer.streamId, allow = false)
                }
            }
        }
    }

    fun toggleAutoAcceptViewers() {
        mutableState.update { current ->
            current.copy(autoAcceptStreamViewers = !current.autoAcceptStreamViewers)
        }
    }

    private fun switchCamera() {
        webRtcManager.switchCamera()
        mutableState.update {
            it.copy(isFrontCamera = webRtcManager.isFrontCamera.value)
        }
    }

    private fun watchStream(remoteClientId: Int, streamId: String) {
        val ownClientId = mutableState.value.snapshot.ownClientId
        if (ownClientId != null && remoteClientId == ownClientId) {
            Log.w(TAG, "watchStream: ignoring request to watch own stream (clientId=$remoteClientId, streamId=$streamId)")
            return
        }
        val ownBroadcastStreamId = mutableState.value.activeBroadcastStreamId
        if (ownBroadcastStreamId != null && streamId == ownBroadcastStreamId) {
            Log.w(TAG, "watchStream: ignoring request to watch own broadcast stream (streamId=$streamId)")
            return
        }
        serviceScope.launch {
            try {
                sessionMutex.withLock {
                    session?.requestJoinStream(remoteClientId, streamId)
                }
                webRtcManager.watchStream(remoteClientId, streamId)
                val streamer = mutableState.value.snapshot.participants.firstOrNull { it.id == remoteClientId }
                val streamInfo = mutableState.value.snapshot.activeStreams.firstOrNull { it.streamId == streamId }
                val watched = WatchedStream(
                    streamId = streamId,
                    clientId = remoteClientId,
                    nickname = streamer?.nickname ?: getString(R.string.stream_video_fallback),
                    type = streamInfo?.type ?: StreamType.CAMERA,
                    name = streamInfo?.description.orEmpty().ifEmpty {
                        when (streamInfo?.type) {
                            StreamType.SCREEN -> getString(R.string.stream_type_screen)
                            StreamType.WINDOW -> getString(R.string.stream_type_window)
                            else -> getString(R.string.stream_type_camera)
                        }
                    },
                )
                mutableState.update { current ->
                    val filtered = current.watchingStreams.filter { it.streamId != streamId }
                    val updated = (filtered + watched).takeLast(4)
                    current.copy(
                        watchingStreamId = streamId,
                        watchingStreamClientId = remoteClientId,
                        watchingStreams = updated,
                    )
                }
            } catch (error: Throwable) {
                System.err.println("TS3_VIDEO: falha ao assistir transmissão: ${error.message}")
            }
        }
    }

    private fun stopWatchingStream(streamId: String? = null) {
        val targetId = streamId ?: mutableState.value.watchingStreamId ?: return
        val item = mutableState.value.watchingStreams.firstOrNull { it.streamId == targetId }
        val clientId = item?.clientId ?: mutableState.value.watchingStreamClientId
        if (clientId != null) {
            serviceScope.launch {
                sessionMutex.withLock {
                    runCatching { session?.leaveStream(clientId, targetId) }
                }
            }
        }
        webRtcManager.stopWatchingStream(targetId)
        mutableState.update { current ->
            val updated = current.watchingStreams.filter { it.streamId != targetId }
            current.copy(
                watchingStreamId = updated.lastOrNull()?.streamId,
                watchingStreamClientId = updated.lastOrNull()?.clientId,
                watchingStreams = updated,
            )
        }
    }

    inner class SessionBinder : Binder() {
        val state: StateFlow<TeamSpeakServiceState>
            get() = this@TeamSpeakService.state

        val webRtc: WebRtcManager
            get() = this@TeamSpeakService.webRtcManager

        fun setPlaybackMuted(muted: Boolean) {
            audioPlayer.setMuted(muted)
            mutableState.update { it.copy(playbackMuted = muted) }
            updateNotification()
        }

        fun setParticipantMuted(key: String, muted: Boolean) {
            this@TeamSpeakService.setParticipantMuted(key, muted)
        }

        fun setParticipantVolume(key: String, volumePercent: Int) {
            this@TeamSpeakService.setParticipantVolume(key, volumePercent)
        }

        fun selectAudioRoute(routeId: Int) {
            audioRouter.selectRoute(routeId)
        }

        fun setMicrophoneMode(mode: MicrophoneMode) {
            this@TeamSpeakService.setMicrophoneMode(mode)
        }

        fun setVadThreshold(threshold: Float) {
            this@TeamSpeakService.setVadThreshold(threshold)
        }

        fun setSuppressionMode(mode: SuppressionMode) {
            this@TeamSpeakService.setSuppressionMode(mode)
        }

        fun setPushToTalkPressed(pressed: Boolean) {
            this@TeamSpeakService.setPushToTalkPressed(pressed)
        }

        fun releasePushToTalk() {
            this@TeamSpeakService.setPushToTalkPressed(false)
        }

        fun joinChannel(channelId: Int, password: String = "") {
            this@TeamSpeakService.joinChannel(channelId, password)
        }

        fun subscribeChannel(channelId: Int) {
            this@TeamSpeakService.subscribeChannel(channelId)
        }

        fun unsubscribeChannel(channelId: Int) {
            this@TeamSpeakService.unsubscribeChannel(channelId)
        }

        fun subscribeAllChannels() {
            this@TeamSpeakService.subscribeAllChannels()
        }

        fun requestClientInfo(clientId: Int) {
            serviceScope.launch {
                runCatching { session?.requestClientInfo(clientId) }
            }
        }

        fun addServerGroup(serverGroupId: Int, clientDatabaseId: Int) {
            updateRank { it.addServerGroupClient(serverGroupId, clientDatabaseId) }
        }

        fun removeServerGroup(serverGroupId: Int, clientDatabaseId: Int) {
            updateRank { it.removeServerGroupClient(serverGroupId, clientDatabaseId) }
        }

        fun setChannelGroup(channelId: Int, channelGroupId: Int, clientDatabaseId: Int) {
            updateRank { it.setClientChannelGroup(channelId, channelGroupId, clientDatabaseId) }
        }

        fun clearRankError() {
            mutableState.update { it.copy(rankError = null) }
        }

        fun sendChatMessage(target: ChatTarget, targetId: Int = 0, message: String) {
            val trimmed = message.trim()
            if (trimmed.isEmpty()) return
            serviceScope.launch {
                val ownId = mutableState.value.snapshot.ownClientId ?: 0
                val ownName = mutableState.value.snapshot.participants
                    .firstOrNull { it.id == ownId }?.nickname ?: "StarClient"
                val resolvedTargetId = if (target == ChatTarget.CHANNEL && targetId == 0) {
                    mutableState.value.snapshot.currentChannelId ?: 0
                } else targetId
                val msg = ChatMessage(
                    target = target,
                    targetId = resolvedTargetId,
                    senderId = ownId,
                    senderName = ownName,
                    message = trimmed,
                    isOwn = true,
                )
                val pending = PendingOutgoingChat(
                    target = target,
                    targetId = resolvedTargetId,
                    message = trimmed,
                    timestampMs = System.currentTimeMillis(),
                )
                synchronized(pendingChatLock) {
                    pendingOutgoingChats.addLast(pending)
                }
                mutableState.update { current ->
                    current.copy(chatMessages = (current.chatMessages + msg).takeLast(MAX_CHAT_HISTORY))
                }
                runCatching {
                    sessionMutex.withLock {
                        session?.sendTextMessage(target, resolvedTargetId, trimmed)
                    }
                }.onFailure {
                    synchronized(pendingChatLock) {
                        pendingOutgoingChats.remove(pending)
                    }
                    mutableState.update { current ->
                        current.copy(chatMessages = current.chatMessages.filterNot { it.id == msg.id })
                    }
                }
            }
        }

        fun markChatRead(target: ChatTarget, peerId: Int = 0) {
            mutableState.update { current ->
                when (target) {
                    ChatTarget.SERVER -> current.copy(unreadServerChat = 0)
                    ChatTarget.CHANNEL -> current.copy(unreadChannelChat = 0)
                    ChatTarget.PRIVATE -> {
                        val updated = current.unreadPrivatePeers.toMutableMap()
                        if (peerId > 0) updated.remove(peerId) else updated.clear()
                        current.copy(unreadPrivatePeers = updated)
                    }
                }
            }
        }

        fun pokeClient(clientId: Int, message: String) {
            serviceScope.launch {
                runCatching {
                    sessionMutex.withLock {
                        session?.pokeClient(clientId, message)
                    }
                }
            }
        }

        fun dismissPoke(pokeId: String) {
            mutableState.update { current ->
                current.copy(pendingPokes = current.pendingPokes.filterNot { it.id == pokeId })
            }
        }

        fun setAway(away: Boolean, message: String = "") {
            mutableState.update { it.copy(isAway = away, awayMessage = if (away) message.trim() else "") }
            serviceScope.launch {
                runCatching {
                    sessionMutex.withLock {
                        session?.setAway(away, message)
                    }
                }
            }
        }

        fun changeNickname(nickname: String) {
            serviceScope.launch {
                runCatching {
                    sessionMutex.withLock {
                        session?.changeNickname(nickname)
                    }
                }
            }
        }

        fun kickClient(clientId: Int, fromServer: Boolean = false, reason: String = "") {
            serviceScope.launch {
                runCatching {
                    sessionMutex.withLock {
                        session?.kickClient(clientId, fromServer, reason)
                    }
                }
            }
        }

        fun setAutoAcceptViewers(enabled: Boolean) {
            mutableState.update { it.copy(autoAcceptStreamViewers = enabled) }
        }

        fun startCameraBroadcast(preset: StreamPreset = StreamPreset.BALANCED_720P_30) {
            this@TeamSpeakService.startCameraBroadcast(preset)
        }

        fun stopCameraBroadcast() {
            this@TeamSpeakService.stopCameraBroadcast()
        }

        fun startScreenBroadcast(
            resultData: Intent,
            preset: StreamPreset = StreamPreset.BALANCED_720P_30,
            shareAudio: Boolean = false,
        ) {
            this@TeamSpeakService.startScreenBroadcast(resultData, preset, shareAudio)
        }

        fun stopScreenBroadcast() {
            this@TeamSpeakService.stopScreenBroadcast()
        }

        fun stopBroadcast() {
            this@TeamSpeakService.stopBroadcast()
        }

        fun switchCamera() {
            this@TeamSpeakService.switchCamera()
        }

        fun watchStream(remoteClientId: Int, streamId: String) {
            this@TeamSpeakService.watchStream(remoteClientId, streamId)
        }

        fun stopWatchingStream(streamId: String? = null) {
            this@TeamSpeakService.stopWatchingStream(streamId)
        }

        fun acceptViewerRequest(viewer: StreamViewer) {
            this@TeamSpeakService.acceptViewerRequest(viewer)
        }

        fun rejectViewerRequest(viewer: StreamViewer) {
            this@TeamSpeakService.rejectViewerRequest(viewer)
        }

        fun toggleAutoAcceptViewers() {
            this@TeamSpeakService.toggleAutoAcceptViewers()
        }

        fun reportMicrophonePermissionDenied() {
            pushToTalkPressed.set(false)
            mutableState.update {
                it.copy(
                    isTransmitting = false,
                    microphoneError = getString(R.string.service_mic_permission_denied),
                )
            }
        }

        fun setAppInForeground(inForeground: Boolean) {
            val wasInForeground = isAppInForeground
            isAppInForeground = inForeground
            if (wasInForeground && !inForeground && overlayOnlyInBackground) {
                // Entering background gives a fresh overlay session unless manually dismissed inside app.
                mutableState.update { it.copy(overlayHiddenForSession = false) }
            }
            reconcileOverlay(mutableState.value)
        }

        fun setInPip(pip: Boolean) {
            isInPip = pip
            reconcileOverlay(mutableState.value)
        }

        fun toggleOverlayVisibility() {
            mutableState.update { it.copy(overlayHiddenForSession = !it.overlayHiddenForSession) }
            reconcileOverlay(mutableState.value)
        }

        fun refreshOverlayState() {
            reconcileOverlay(mutableState.value)
        }
    }

    private sealed interface AttemptResult {
        data object Success : AttemptResult
        data object Stale : AttemptResult
        data class Failed(
            val status: ConnectionStatus,
            val retryable: Boolean,
        ) : AttemptResult
    }

    private fun consumeMatchingOutgoingEchoLocked(message: ChatMessage, nowMs: Long): Boolean {
        while (
            pendingOutgoingChats.isNotEmpty() &&
            nowMs - pendingOutgoingChats.first().timestampMs > PENDING_CHAT_ECHO_TTL_MS
        ) {
            pendingOutgoingChats.removeFirst()
        }
        val normalizedIncoming = message.message.trim()
        val matchIndex = pendingOutgoingChats.indexOfFirst { pending ->
            pending.target == message.target &&
                pending.message == normalizedIncoming &&
                (pending.target != ChatTarget.PRIVATE || message.targetId <= 0 || pending.targetId == message.targetId)
        }
        if (matchIndex < 0) return false
        pendingOutgoingChats.removeAt(matchIndex)
        return true
    }

    private data class PendingOutgoingChat(
        val target: ChatTarget,
        val targetId: Int,
        val message: String,
        val timestampMs: Long,
    )

    private data class ChannelTarget(
        val id: Int,
        val password: String,
    )

    companion object {
        private const val ACTION_CONNECT = "io.github.mewshiam.starclient.action.CONNECT"
        private const val ACTION_DISCONNECT = "io.github.mewshiam.starclient.action.DISCONNECT"
        private const val ACTION_STOP_BROADCAST = "io.github.mewshiam.starclient.action.STOP_BROADCAST"
        private const val ACTION_TOGGLE_MUTE = "io.github.mewshiam.starclient.action.TOGGLE_MUTE"
        private const val ACTION_TOGGLE_DEAFEN = "io.github.mewshiam.starclient.action.TOGGLE_DEAFEN"
        private const val ACTION_TOGGLE_OVERLAY = "io.github.mewshiam.starclient.action.TOGGLE_OVERLAY"
        private const val TAG = "StarClientService"
        private const val EXTRA_HOST = "host"
        private const val EXTRA_PORT = "port"
        private const val EXTRA_NICKNAME = "nickname"
        private const val EXTRA_PASSWORD = "password"
        private const val EXTRA_DISPLAY_NAME = "display_name"
        private const val NOTIFICATION_CHANNEL_ID = "starclient_connection"
        private const val NOTIFICATION_ID = 4103
        private const val STABLE_CONNECTION_MS = 30_000L
        private const val DIAGNOSTICS_POLL_INTERVAL_MS = 2_000L
        private const val SPEAKER_POLL_INTERVAL_MS = 150L
        private const val PENDING_CHAT_ECHO_TTL_MS = 15_000L
        private const val MAX_CHAT_HISTORY = 200
        private const val MAX_PARTICIPANT_VOLUME_PERCENT = 200
        private val foregroundPhases = setOf(
            ConnectionPhase.CONNECTING,
            ConnectionPhase.RECONNECTING,
            ConnectionPhase.CONNECTED,
            ConnectionPhase.DISCONNECTING,
        )
        private val interruptibleConnectionPhases = setOf(
            ConnectionPhase.CONNECTING,
            ConnectionPhase.RECONNECTING,
        )

        fun connect(context: Context, config: ServerConfig) {
            val intent = Intent(context, TeamSpeakService::class.java)
                .setAction(ACTION_CONNECT)
                .putExtra(EXTRA_HOST, config.host)
                .putExtra(EXTRA_PORT, config.port ?: -1)
                .putExtra(EXTRA_NICKNAME, config.nickname)
                .putExtra(EXTRA_PASSWORD, config.password)
                .putExtra(EXTRA_DISPLAY_NAME, config.displayName)
            ContextCompat.startForegroundService(context, intent)
        }

        fun disconnect(context: Context) {
            context.startService(
                Intent(context, TeamSpeakService::class.java).setAction(ACTION_DISCONNECT),
            )
        }
    }
}
