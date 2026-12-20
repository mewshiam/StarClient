package io.github.mewshiam.starclient.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mewshiam.starclient.app.ConnectionFormState
import io.github.mewshiam.starclient.app.MainTab
import io.github.mewshiam.starclient.app.R
import io.github.mewshiam.starclient.app.data.SavedServer
import io.github.mewshiam.starclient.app.data.UserPreferences
import io.github.mewshiam.starclient.app.service.MicrophoneMode
import io.github.mewshiam.starclient.app.service.StreamViewer
import io.github.mewshiam.starclient.app.service.TeamSpeakServiceState
import io.github.mewshiam.starclient.app.service.WatchedStream
import io.github.mewshiam.starclient.app.ui.components.labelRes
import io.github.mewshiam.starclient.app.ui.home.HomeHubScreen
import io.github.mewshiam.starclient.app.ui.theme.AccentPreset
import io.github.mewshiam.starclient.app.ui.theme.AppThemeMode
import io.github.mewshiam.starclient.app.ui.workspace.ConnectedWorkspaceScreen
import io.github.mewshiam.starclient.app.video.WebRtcManager
import io.github.mewshiam.starclient.app.video.WebRtcVideoView
import io.github.mewshiam.starclient.audio.opus.SuppressionMode
import io.github.mewshiam.starclient.protocol.ChatTarget
import io.github.mewshiam.starclient.protocol.ConnectionPhase
import io.github.mewshiam.starclient.protocol.StreamPreset
import io.github.mewshiam.starclient.protocol.StreamType
import org.webrtc.RendererCommon

@Composable
fun StarClientRoot(
    savedServers: List<SavedServer>,
    lastSelectedServerId: String?,
    activeTab: MainTab,
    onTabChanged: (MainTab) -> Unit,
    quickForm: ConnectionFormState,
    onQuickHostChanged: (String) -> Unit,
    onQuickPortChanged: (String) -> Unit,
    onQuickNoPortChanged: (Boolean) -> Unit,
    onQuickNicknameChanged: (String) -> Unit,
    onQuickPasswordChanged: (String) -> Unit,
    onQuickSaveToListChanged: (Boolean) -> Unit,
    onQuickServerNameChanged: (String) -> Unit,
    onQuickConnect: () -> Unit,
    onConnectToSavedServer: (SavedServer) -> Unit,
    onToggleFavoriteServer: (String) -> Unit,
    onDuplicateServer: (SavedServer) -> Unit,
    onOpenAddServer: () -> Unit,
    onOpenEditServer: (SavedServer) -> Unit,
    editingServer: SavedServer?,
    isCreatingNew: Boolean,
    onDismissEditor: () -> Unit,
    onSaveServer: (SavedServer, Boolean) -> Unit,
    onDeleteServer: (String) -> Unit,
    serviceState: TeamSpeakServiceState,
    userPreferences: UserPreferences,
    identityUid: String,
    onDisconnect: () -> Unit,
    onPlaybackMutedChange: (Boolean) -> Unit,
    onParticipantMutedChange: (String, Boolean) -> Unit,
    onParticipantVolumeChange: (String, Int) -> Unit,
    onAudioRouteSelected: (Int) -> Unit,
    onMicrophoneModeChanged: (MicrophoneMode) -> Unit,
    onPushToTalkChanged: (Boolean) -> Unit,
    onVadThresholdChanged: (Float) -> Unit,
    onSuppressionModeChanged: (SuppressionMode) -> Unit,
    onJoinChannel: (Int, String) -> Unit,
    onSubscribeChannel: (Int) -> Unit,
    onUnsubscribeChannel: (Int) -> Unit,
    onSubscribeAllChannels: () -> Unit,
    onRequestClientInfo: (Int) -> Unit,
    onAddServerGroup: (Int, Int) -> Unit,
    onRemoveServerGroup: (Int, Int) -> Unit,
    onSetChannelGroup: (Int, Int, Int) -> Unit,
    onClearRankError: () -> Unit,
    onSendChatMessage: (ChatTarget, Int, String) -> Unit,
    onMarkChatRead: (ChatTarget, Int) -> Unit,
    onPokeClient: (Int, String) -> Unit,
    onDismissPoke: (String) -> Unit,
    onSetAway: (Boolean, String) -> Unit,
    onChangeNickname: (String) -> Unit,
    onKickClient: (Int, Boolean, String) -> Unit,
    webRtcManager: WebRtcManager?,
    onStartCameraBroadcast: (StreamPreset) -> Unit,
    onStopCameraBroadcast: () -> Unit,
    onStartScreenBroadcast: (StreamPreset, Boolean) -> Unit,
    onStopScreenBroadcast: () -> Unit,
    onSwitchCamera: () -> Unit,
    onWatchStream: (Int, String) -> Unit,
    onStopWatchingStream: (String?) -> Unit,
    onAcceptViewer: (StreamViewer) -> Unit,
    onRejectViewer: (StreamViewer) -> Unit,
    onToggleAutoAcceptViewers: () -> Unit,
    isLandscape: Boolean,
    onToggleOrientation: (Boolean) -> Unit,
    isInPip: Boolean,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    onAccentPresetChanged: (AccentPreset) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onCompactChannelListChanged: (Boolean) -> Unit,
    onDefaultNicknameChanged: (String) -> Unit,
    onDefaultMicModeChanged: (MicrophoneMode) -> Unit,
    onPttHapticChanged: (Boolean) -> Unit,
    onSingleTapJoinChanged: (Boolean) -> Unit,
    onConfirmChannelSwitchChanged: (Boolean) -> Unit,
    onConfirmDisconnectChanged: (Boolean) -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onDefaultStreamPresetChanged: (StreamPreset) -> Unit,
    onAutoAcceptViewersDefaultChanged: (Boolean) -> Unit,
    onVoiceOverlayEnabledChanged: (Boolean) -> Unit,
    onOverlayOnlyInBackgroundChanged: (Boolean) -> Unit,
    onOverlayShowPttButtonChanged: (Boolean) -> Unit,
    onOverlayOpacityChanged: (Float) -> Unit,
    onToggleOverlayVisibility: () -> Unit,
    onExportIdentity: suspend () -> String,
    onImportIdentity: suspend (String) -> Boolean,
    onRegenerateIdentity: suspend () -> String,
    onExportBookmarks: suspend () -> String,
    onImportBookmarks: suspend (String) -> Int,
) {
    if (isInPip) {
        val stream = serviceState.watchingStreams.lastOrNull()
        val remoteVideoTracks = webRtcManager?.remoteVideoTracks?.collectAsStateWithLifecycle()?.value.orEmpty()
        val videoTrack = stream?.let { remoteVideoTracks[it.streamId] }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            if (videoTrack != null && webRtcManager != null) {
                WebRtcVideoView(
                    videoTrack = videoTrack,
                    eglBaseContext = webRtcManager.eglBase.eglBaseContext,
                    scalingType = RendererCommon.ScalingType.SCALE_ASPECT_FIT,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        return
    }

    var fullscreenStreamId by rememberSaveable { mutableStateOf<String?>(null) }
    var streamDialogType by rememberSaveable { mutableStateOf<StreamDialogType?>(null) }

    streamDialogType?.let { type ->
        StreamConfigDialog(
            type = type,
            initialPreset = userPreferences.defaultStreamPreset,
            onDismiss = { streamDialogType = null },
            onConfirm = { preset, shareAudio ->
                streamDialogType = null
                if (type == StreamDialogType.CAMERA) {
                    onStartCameraBroadcast(preset)
                } else {
                    onStartScreenBroadcast(preset, shareAudio)
                }
            },
        )
    }

    val activeWatchedStreams = serviceState.watchingStreams.ifEmpty {
        serviceState.watchingStreamId?.let { sId ->
            val streamer = serviceState.snapshot.participants.firstOrNull { it.id == serviceState.watchingStreamClientId }
            val streamInfo = serviceState.snapshot.activeStreams.firstOrNull { it.streamId == sId }
            val type = streamInfo?.type ?: StreamType.CAMERA
            listOf(
                WatchedStream(
                    streamId = sId,
                    clientId = serviceState.watchingStreamClientId ?: 0,
                    nickname = streamer?.nickname ?: stringResource(R.string.stream_video_fallback),
                    type = type,
                    name = streamInfo?.description.orEmpty().ifEmpty { stringResource(type.labelRes()) },
                ),
            )
        } ?: emptyList()
    }

    val fullscreenStream = activeWatchedStreams.firstOrNull { it.streamId == fullscreenStreamId }
    if (fullscreenStream != null && webRtcManager != null) {
        val remoteVideoTracks by webRtcManager.remoteVideoTracks.collectAsStateWithLifecycle()
        FullscreenStreamOverlay(
            stream = fullscreenStream,
            allWatchedStreams = activeWatchedStreams,
            videoTrack = remoteVideoTracks[fullscreenStream.streamId],
            eglBaseContext = webRtcManager.eglBase.eglBaseContext,
            onClose = { fullscreenStreamId = null },
            onSelectStream = { newId -> fullscreenStreamId = newId },
            onToggleOrientation = onToggleOrientation,
            isLandscape = isLandscape,
        )
        return
    }

    if (serviceState.status.phase == ConnectionPhase.CONNECTED ||
        serviceState.status.phase == ConnectionPhase.DISCONNECTING
    ) {
        ConnectedWorkspaceScreen(
            state = serviceState,
            webRtcManager = webRtcManager,
            userPreferences = userPreferences,
            identityUid = identityUid,
            onDisconnect = onDisconnect,
            onPlaybackMutedChange = onPlaybackMutedChange,
            onParticipantMutedChange = onParticipantMutedChange,
            onParticipantVolumeChange = onParticipantVolumeChange,
            onAudioRouteSelected = onAudioRouteSelected,
            onMicrophoneModeChanged = onMicrophoneModeChanged,
            onPushToTalkChanged = onPushToTalkChanged,
            onVadThresholdChanged = onVadThresholdChanged,
            onSuppressionModeChanged = onSuppressionModeChanged,
            onJoinChannel = onJoinChannel,
            onSubscribeChannel = onSubscribeChannel,
            onUnsubscribeChannel = onUnsubscribeChannel,
            onSubscribeAllChannels = onSubscribeAllChannels,
            onRequestClientInfo = onRequestClientInfo,
            onAddServerGroup = onAddServerGroup,
            onRemoveServerGroup = onRemoveServerGroup,
            onSetChannelGroup = onSetChannelGroup,
            onClearRankError = onClearRankError,
            onSendChatMessage = onSendChatMessage,
            onMarkChatRead = onMarkChatRead,
            onPokeClient = onPokeClient,
            onDismissPoke = onDismissPoke,
            onSetAway = onSetAway,
            onChangeNickname = onChangeNickname,
            onKickClient = onKickClient,
            onOpenCameraDialog = { streamDialogType = StreamDialogType.CAMERA },
            onStopCamera = onStopCameraBroadcast,
            onOpenScreenDialog = { streamDialogType = StreamDialogType.SCREEN },
            onStopScreen = onStopScreenBroadcast,
            onSwitchCamera = onSwitchCamera,
            onWatchStream = onWatchStream,
            onStopWatchingStream = onStopWatchingStream,
            onOpenFullscreen = { id -> fullscreenStreamId = id },
            onAcceptViewer = onAcceptViewer,
            onRejectViewer = onRejectViewer,
            onToggleAutoAcceptViewers = onToggleAutoAcceptViewers,
            onThemeModeChanged = onThemeModeChanged,
            onAccentPresetChanged = onAccentPresetChanged,
            onDynamicColorChanged = onDynamicColorChanged,
            onCompactChannelListChanged = onCompactChannelListChanged,
            onDefaultNicknameChanged = onDefaultNicknameChanged,
            onDefaultMicModeChanged = onDefaultMicModeChanged,
            onPttHapticChanged = onPttHapticChanged,
            onSingleTapJoinChanged = onSingleTapJoinChanged,
            onConfirmChannelSwitchChanged = onConfirmChannelSwitchChanged,
            onConfirmDisconnectChanged = onConfirmDisconnectChanged,
            onKeepScreenOnChanged = onKeepScreenOnChanged,
            onDefaultStreamPresetChanged = onDefaultStreamPresetChanged,
            onAutoAcceptViewersDefaultChanged = onAutoAcceptViewersDefaultChanged,
            onVoiceOverlayEnabledChanged = onVoiceOverlayEnabledChanged,
            onOverlayOnlyInBackgroundChanged = onOverlayOnlyInBackgroundChanged,
            onOverlayShowPttButtonChanged = onOverlayShowPttButtonChanged,
            onOverlayOpacityChanged = onOverlayOpacityChanged,
            onToggleOverlayVisibility = onToggleOverlayVisibility,
            onExportIdentity = onExportIdentity,
            onImportIdentity = onImportIdentity,
            onRegenerateIdentity = onRegenerateIdentity,
            onExportBookmarks = onExportBookmarks,
            onImportBookmarks = onImportBookmarks,
        )
    } else {
        HomeHubScreen(
            savedServers = savedServers,
            lastSelectedServerId = lastSelectedServerId,
            activeTab = activeTab,
            onTabChanged = onTabChanged,
            quickForm = quickForm,
            onQuickHostChanged = onQuickHostChanged,
            onQuickPortChanged = onQuickPortChanged,
            onQuickNoPortChanged = onQuickNoPortChanged,
            onQuickNicknameChanged = onQuickNicknameChanged,
            onQuickPasswordChanged = onQuickPasswordChanged,
            onQuickSaveToListChanged = onQuickSaveToListChanged,
            onQuickServerNameChanged = onQuickServerNameChanged,
            onQuickConnect = onQuickConnect,
            onConnectToSavedServer = onConnectToSavedServer,
            onToggleFavoriteServer = onToggleFavoriteServer,
            onDuplicateServer = onDuplicateServer,
            onOpenAddServer = onOpenAddServer,
            onOpenEditServer = onOpenEditServer,
            editingServer = editingServer,
            isCreatingNew = isCreatingNew,
            onDismissEditor = onDismissEditor,
            onSaveServer = onSaveServer,
            onDeleteServer = onDeleteServer,
            serviceState = serviceState,
            onCancelConnection = onDisconnect,
            userPreferences = userPreferences,
            suppressionMode = serviceState.suppressionMode,
            identityUid = identityUid,
            onThemeModeChanged = onThemeModeChanged,
            onAccentPresetChanged = onAccentPresetChanged,
            onDynamicColorChanged = onDynamicColorChanged,
            onCompactChannelListChanged = onCompactChannelListChanged,
            onDefaultNicknameChanged = onDefaultNicknameChanged,
            onDefaultMicModeChanged = onDefaultMicModeChanged,
            onVadThresholdChanged = onVadThresholdChanged,
            onSuppressionModeChanged = onSuppressionModeChanged,
            onPttHapticChanged = onPttHapticChanged,
            onSingleTapJoinChanged = onSingleTapJoinChanged,
            onConfirmChannelSwitchChanged = onConfirmChannelSwitchChanged,
            onConfirmDisconnectChanged = onConfirmDisconnectChanged,
            onKeepScreenOnChanged = onKeepScreenOnChanged,
            onDefaultStreamPresetChanged = onDefaultStreamPresetChanged,
            onAutoAcceptViewersDefaultChanged = onAutoAcceptViewersDefaultChanged,
            onVoiceOverlayEnabledChanged = onVoiceOverlayEnabledChanged,
            onOverlayOnlyInBackgroundChanged = onOverlayOnlyInBackgroundChanged,
            onOverlayShowPttButtonChanged = onOverlayShowPttButtonChanged,
            onOverlayOpacityChanged = onOverlayOpacityChanged,
            onExportIdentity = onExportIdentity,
            onImportIdentity = onImportIdentity,
            onRegenerateIdentity = onRegenerateIdentity,
            onExportBookmarks = onExportBookmarks,
            onImportBookmarks = onImportBookmarks,
        )
    }
}
