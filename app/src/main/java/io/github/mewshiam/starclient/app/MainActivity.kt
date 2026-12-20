package io.github.mewshiam.starclient.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.util.Rational
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mewshiam.starclient.app.service.MicrophoneMode
import io.github.mewshiam.starclient.app.service.TeamSpeakService
import io.github.mewshiam.starclient.app.service.TeamSpeakServiceState
import io.github.mewshiam.starclient.app.ui.StarClientRoot
import io.github.mewshiam.starclient.app.ui.theme.StarClientTheme
import io.github.mewshiam.starclient.audio.opus.SuppressionMode
import io.github.mewshiam.starclient.protocol.ServerConfig
import io.github.mewshiam.starclient.protocol.StreamPreset
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : AppCompatActivity() {
    private val viewModel by viewModels<MainViewModel>()
    private var serviceBinder by mutableStateOf<TeamSpeakService.SessionBinder?>(null)
    private var isBound = false
    private var pendingConnection: ServerConfig? = null
    private var pendingMicrophoneMode: MicrophoneMode? = null
    private var pushToTalkPressed = false
    private var isLandscape by mutableStateOf(false)
    private var isInPip by mutableStateOf(false)
    private var pendingCameraPreset: StreamPreset = StreamPreset.BALANCED_720P_30
    private var pendingScreenPreset: StreamPreset = StreamPreset.BALANCED_720P_30
    private var pendingScreenAudio: Boolean = false
    private var isActivityStarted = false

    private val overlayPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val granted = Settings.canDrawOverlays(this)
        viewModel.setVoiceOverlayEnabled(granted)
        serviceBinder?.refreshOverlayState()
    }

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        pendingConnection?.let { TeamSpeakService.connect(this, it) }
        pendingConnection = null
    }

    private val microphonePermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val requestedMode = pendingMicrophoneMode
        pendingMicrophoneMode = null
        if (granted && requestedMode != null) {
            serviceBinder?.setMicrophoneMode(requestedMode)
        } else if (granted && pushToTalkPressed) {
            serviceBinder?.setPushToTalkPressed(true)
        } else if (!granted) {
            pushToTalkPressed = false
            serviceBinder?.reportMicrophonePermissionDenied()
        }
    }

    private val cameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            serviceBinder?.startCameraBroadcast(pendingCameraPreset)
        }
    }

    private val screenCapturePermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) {
            serviceBinder?.startScreenBroadcast(data, pendingScreenPreset, pendingScreenAudio)
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val typed = binder as? TeamSpeakService.SessionBinder
            serviceBinder = typed
            typed?.setAppInForeground(isActivityStarted)
            typed?.setInPip(isInPip)
            typed?.refreshOverlayState()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            serviceBinder = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        handleDeepLinkIntent(intent)

        setContent {
            val userPreferences by viewModel.userPreferences.collectAsStateWithLifecycle()

            StarClientTheme(
                themeMode = userPreferences.themeMode,
                accentPreset = userPreferences.accentPreset,
                dynamicColor = userPreferences.dynamicColor,
            ) {
                val fallbackState = remember { MutableStateFlow(TeamSpeakServiceState()) }
                val serviceState by (serviceBinder?.state ?: fallbackState)
                    .collectAsStateWithLifecycle()
                val savedServers by viewModel.savedServers.collectAsStateWithLifecycle()
                val lastSelectedServerId by viewModel.lastSelectedServerId.collectAsStateWithLifecycle()
                val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
                val quickForm by viewModel.quickForm.collectAsStateWithLifecycle()
                val editingServer by viewModel.editingServer.collectAsStateWithLifecycle()
                val isCreatingNew by viewModel.isCreatingNew.collectAsStateWithLifecycle()
                val identityUid by viewModel.identityUid.collectAsStateWithLifecycle()

                val isVideoActive = serviceState.isBroadcastingCamera ||
                    serviceState.isBroadcastingScreen ||
                    serviceState.watchingStreams.isNotEmpty()
                val keepScreenOn = userPreferences.keepScreenOnWhenStreaming && isVideoActive
                DisposableEffect(keepScreenOn) {
                    if (keepScreenOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    onDispose {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                StarClientRoot(
                    savedServers = savedServers,
                    lastSelectedServerId = lastSelectedServerId,
                    activeTab = activeTab,
                    onTabChanged = viewModel::setActiveTab,
                    quickForm = quickForm,
                    onQuickHostChanged = viewModel::setQuickHost,
                    onQuickPortChanged = viewModel::setQuickPort,
                    onQuickNoPortChanged = viewModel::setQuickNoPort,
                    onQuickNicknameChanged = viewModel::setQuickNickname,
                    onQuickPasswordChanged = viewModel::setQuickPassword,
                    onQuickSaveToListChanged = viewModel::setQuickSaveToList,
                    onQuickServerNameChanged = viewModel::setQuickServerName,
                    onQuickConnect = {
                        viewModel.submitQuickConnect()?.let(::requestConnection)
                    },
                    onConnectToSavedServer = { server ->
                        requestConnection(viewModel.connectToSavedServer(server))
                    },
                    onToggleFavoriteServer = viewModel::toggleFavoriteServer,
                    onDuplicateServer = viewModel::duplicateServer,
                    onOpenAddServer = viewModel::openAddServerDialog,
                    onOpenEditServer = viewModel::openEditServerDialog,
                    editingServer = editingServer,
                    isCreatingNew = isCreatingNew,
                    onDismissEditor = viewModel::dismissEditorDialog,
                    onSaveServer = { server, connectImmediately ->
                        val config = viewModel.saveEditingServer(server, connectImmediately)
                        if (connectImmediately && config != null) {
                            requestConnection(config)
                        }
                    },
                    onDeleteServer = viewModel::deleteServer,
                    serviceState = serviceState,
                    userPreferences = userPreferences,
                    identityUid = identityUid,
                    onDisconnect = { TeamSpeakService.disconnect(this) },
                    onPlaybackMutedChange = { muted -> serviceBinder?.setPlaybackMuted(muted) },
                    onParticipantMutedChange = { key, muted -> serviceBinder?.setParticipantMuted(key, muted) },
                    onParticipantVolumeChange = { key, vol -> serviceBinder?.setParticipantVolume(key, vol) },
                    onAudioRouteSelected = { routeId -> serviceBinder?.selectAudioRoute(routeId) },
                    onMicrophoneModeChanged = ::setMicrophoneMode,
                    onPushToTalkChanged = ::setPushToTalkPressed,
                    onVadThresholdChanged = { threshold ->
                        viewModel.setVadThreshold(threshold)
                        serviceBinder?.setVadThreshold(threshold)
                    },
                    onSuppressionModeChanged = ::onSuppressionModeChanged,
                    onJoinChannel = { channelId, password -> serviceBinder?.joinChannel(channelId, password) },
                    onSubscribeChannel = { channelId -> serviceBinder?.subscribeChannel(channelId) },
                    onUnsubscribeChannel = { channelId -> serviceBinder?.unsubscribeChannel(channelId) },
                    onSubscribeAllChannels = { serviceBinder?.subscribeAllChannels() },
                    onRequestClientInfo = { clientId -> serviceBinder?.requestClientInfo(clientId) },
                    onAddServerGroup = { groupId, dbId -> serviceBinder?.addServerGroup(groupId, dbId) },
                    onRemoveServerGroup = { groupId, dbId -> serviceBinder?.removeServerGroup(groupId, dbId) },
                    onSetChannelGroup = { channelId, groupId, dbId -> serviceBinder?.setChannelGroup(channelId, groupId, dbId) },
                    onClearRankError = { serviceBinder?.clearRankError() },
                    onSendChatMessage = { target, targetId, msg ->
                        serviceBinder?.sendChatMessage(target, targetId, msg)
                    },
                    onMarkChatRead = { target, peerId -> serviceBinder?.markChatRead(target, peerId) },
                    onPokeClient = { clientId, msg -> serviceBinder?.pokeClient(clientId, msg) },
                    onDismissPoke = { pokeId -> serviceBinder?.dismissPoke(pokeId) },
                    onSetAway = { away, msg -> serviceBinder?.setAway(away, msg) },
                    onChangeNickname = { nick -> serviceBinder?.changeNickname(nick) },
                    onKickClient = { clientId, fromServer, reason ->
                        serviceBinder?.kickClient(clientId, fromServer, reason)
                    },
                    webRtcManager = serviceBinder?.webRtc,
                    onStartCameraBroadcast = { preset ->
                        pendingCameraPreset = preset
                        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                            serviceBinder?.startCameraBroadcast(preset)
                        } else {
                            cameraPermission.launch(Manifest.permission.CAMERA)
                        }
                    },
                    onStopCameraBroadcast = { serviceBinder?.stopCameraBroadcast() },
                    onStartScreenBroadcast = { preset, shareAudio ->
                        pendingScreenPreset = preset
                        pendingScreenAudio = shareAudio
                        val mediaProjectionManager = getSystemService(MediaProjectionManager::class.java)
                        screenCapturePermission.launch(mediaProjectionManager.createScreenCaptureIntent())
                    },
                    onStopScreenBroadcast = { serviceBinder?.stopScreenBroadcast() },
                    onSwitchCamera = { serviceBinder?.switchCamera() },
                    onWatchStream = { clientId, streamId -> serviceBinder?.watchStream(clientId, streamId) },
                    onStopWatchingStream = { streamId -> serviceBinder?.stopWatchingStream(streamId) },
                    onAcceptViewer = { viewer -> serviceBinder?.acceptViewerRequest(viewer) },
                    onRejectViewer = { viewer -> serviceBinder?.rejectViewerRequest(viewer) },
                    onToggleAutoAcceptViewers = { serviceBinder?.toggleAutoAcceptViewers() },
                    isLandscape = isLandscape,
                    onToggleOrientation = ::setOrientation,
                    isInPip = isInPip,
                    onThemeModeChanged = viewModel::setThemeMode,
                    onAccentPresetChanged = viewModel::setAccentPreset,
                    onDynamicColorChanged = viewModel::setDynamicColor,
                    onCompactChannelListChanged = viewModel::setCompactChannelList,
                    onDefaultNicknameChanged = viewModel::setDefaultNickname,
                    onDefaultMicModeChanged = { mode ->
                        viewModel.setDefaultMicMode(mode)
                        setMicrophoneMode(mode)
                    },
                    onPttHapticChanged = viewModel::setPttHapticFeedback,
                    onSingleTapJoinChanged = viewModel::setSingleTapJoinChannel,
                    onConfirmChannelSwitchChanged = viewModel::setConfirmChannelSwitchWhenOccupied,
                    onConfirmDisconnectChanged = viewModel::setConfirmDisconnect,
                    onKeepScreenOnChanged = viewModel::setKeepScreenOnWhenStreaming,
                    onDefaultStreamPresetChanged = viewModel::setDefaultStreamPreset,
                    onAutoAcceptViewersDefaultChanged = { enabled ->
                        viewModel.setAutoAcceptViewersDefault(enabled)
                        serviceBinder?.setAutoAcceptViewers(enabled)
                    },
                    onVoiceOverlayEnabledChanged = ::setVoiceOverlayEnabled,
                    onOverlayOnlyInBackgroundChanged = viewModel::setOverlayOnlyInBackground,
                    onOverlayShowPttButtonChanged = viewModel::setOverlayShowPttButton,
                    onOverlayOpacityChanged = viewModel::setOverlayOpacity,
                    onToggleOverlayVisibility = { serviceBinder?.toggleOverlayVisibility() },
                    onExportIdentity = viewModel::exportIdentity,
                    onImportIdentity = viewModel::importIdentity,
                    onRegenerateIdentity = viewModel::regenerateIdentity,
                    onExportBookmarks = viewModel::exportBookmarksJson,
                    onImportBookmarks = viewModel::importBookmarksJson,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val data = intent?.dataString ?: return
        if (data.startsWith("ts3server://", ignoreCase = true)) {
            viewModel.applyDeepLink(data)
        }
    }

    override fun onStart() {
        super.onStart()
        isActivityStarted = true
        serviceBinder?.setAppInForeground(true)
        isBound = bindService(
            Intent(this, TeamSpeakService::class.java),
            serviceConnection,
            Context.BIND_AUTO_CREATE,
        )
    }

    override fun onPause() {
        pushToTalkPressed = false
        serviceBinder?.releasePushToTalk()
        super.onPause()
    }

    override fun onStop() {
        isActivityStarted = false
        pushToTalkPressed = false
        serviceBinder?.releasePushToTalk()
        serviceBinder?.setAppInForeground(false)
        if (isBound) {
            unbindService(serviceConnection)
            isBound = false
            serviceBinder = null
        }
        super.onStop()
    }

    private fun setVoiceOverlayEnabled(enabled: Boolean) {
        if (!enabled) {
            viewModel.setVoiceOverlayEnabled(false)
            return
        }
        if (Settings.canDrawOverlays(this)) {
            viewModel.setVoiceOverlayEnabled(true)
            serviceBinder?.refreshOverlayState()
        } else {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName"),
            )
            runCatching { overlayPermissionLauncher.launch(intent) }
                .onFailure {
                    runCatching {
                        overlayPermissionLauncher.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                    }
                }
        }
    }

    private fun requestConnection(config: ServerConfig) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingConnection = config
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            TeamSpeakService.connect(this, config)
        }
    }

    private fun setPushToTalkPressed(pressed: Boolean) {
        pushToTalkPressed = pressed
        if (!pressed) {
            serviceBinder?.setPushToTalkPressed(false)
            return
        }

        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            serviceBinder?.setPushToTalkPressed(true)
        } else {
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun setMicrophoneMode(mode: MicrophoneMode) {
        pushToTalkPressed = false
        serviceBinder?.releasePushToTalk()
        if (
            (mode == MicrophoneMode.CONTINUOUS || mode == MicrophoneMode.VOICE_ACTIVITY) &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingMicrophoneMode = mode
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            pendingMicrophoneMode = null
            serviceBinder?.setMicrophoneMode(mode)
        }
    }

    private fun onSuppressionModeChanged(mode: SuppressionMode) {
        serviceBinder?.setSuppressionMode(mode)
    }

    private fun setOrientation(landscape: Boolean) {
        isLandscape = landscape
        requestedOrientation = if (landscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        isLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPip = isInPictureInPictureMode
        serviceBinder?.setInPip(isInPictureInPictureMode)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val hasStream = serviceBinder?.state?.value?.watchingStreams?.isNotEmpty() == true ||
            serviceBinder?.state?.value?.watchingStreamId != null
        if (hasStream && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            } catch (_: Exception) {
            }
        }
    }
}
