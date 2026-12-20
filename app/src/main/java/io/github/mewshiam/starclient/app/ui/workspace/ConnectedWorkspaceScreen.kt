package io.github.mewshiam.starclient.app.ui.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.mewshiam.starclient.app.R
import io.github.mewshiam.starclient.app.data.UserPreferences
import io.github.mewshiam.starclient.app.service.MicrophoneMode
import io.github.mewshiam.starclient.app.service.ParticipantAudioSettings
import io.github.mewshiam.starclient.app.service.StreamViewer
import io.github.mewshiam.starclient.app.service.TeamSpeakServiceState
import io.github.mewshiam.starclient.app.service.audioControlKey
import io.github.mewshiam.starclient.app.ui.components.ConnectionPhasePill
import io.github.mewshiam.starclient.app.ui.settings.SettingsScreen
import io.github.mewshiam.starclient.app.ui.theme.AccentPreset
import io.github.mewshiam.starclient.app.ui.theme.AppThemeMode
import io.github.mewshiam.starclient.app.ui.theme.LocalStarColors
import io.github.mewshiam.starclient.app.video.WebRtcManager
import io.github.mewshiam.starclient.audio.opus.SuppressionMode
import io.github.mewshiam.starclient.protocol.ChatTarget
import io.github.mewshiam.starclient.protocol.StreamPreset
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectedWorkspaceScreen(
    state: TeamSpeakServiceState,
    webRtcManager: WebRtcManager?,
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
    onOpenCameraDialog: () -> Unit,
    onStopCamera: () -> Unit,
    onOpenScreenDialog: () -> Unit,
    onStopScreen: () -> Unit,
    onSwitchCamera: () -> Unit,
    onWatchStream: (Int, String) -> Unit,
    onStopWatchingStream: (String?) -> Unit,
    onOpenFullscreen: (String) -> Unit,
    onAcceptViewer: (StreamViewer) -> Unit,
    onRejectViewer: (StreamViewer) -> Unit,
    onToggleAutoAcceptViewers: () -> Unit,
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
    val starColors = LocalStarColors.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val pagerState = rememberPagerState(pageCount = { 3 })

    var chatTarget by remember { mutableStateOf(ChatTarget.CHANNEL) }
    var directPeerId by remember { mutableStateOf<Int?>(null) }
    var showDisconnectConfirm by remember { mutableStateOf(false) }
    var showAwayDialog by remember { mutableStateOf(false) }
    var showNicknameDialog by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showTopBarMenu by remember { mutableStateOf(false) }

    val ownParticipant = state.snapshot.participants.firstOrNull { it.id == state.snapshot.ownClientId }
    val displayServerName = state.displayServerName.ifBlank { stringResource(R.string.app_name) }

    Scaffold(
        containerColor = starColors.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(
                color = starColors.panel,
                border = BorderStroke(0.5.dp, starColors.borderSubtle),
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayServerName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ConnectionPhasePill(
                                    phase = state.status.phase,
                                    pingMs = state.diagnostics.pingMs,
                                )
                                Text(
                                    text = stringResource(R.string.online_count, state.snapshot.participants.size),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (state.isAway) {
                                    Icon(
                                        imageVector = Icons.Outlined.PauseCircle,
                                        contentDescription = stringResource(R.string.away_set_title),
                                        tint = starColors.awayStatus,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Box {
                                IconButton(
                                    onClick = { showTopBarMenu = true },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = stringResource(R.string.action_more),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                DropdownMenu(
                                    expanded = showTopBarMenu,
                                    onDismissRequest = { showTopBarMenu = false },
                                    containerColor = starColors.panel,
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.profile_title)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Info,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        onClick = {
                                            showTopBarMenu = false
                                            ownParticipant?.id?.let(onRequestClientInfo)
                                            showProfileSheet = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.away_set_title)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.PauseCircle,
                                                contentDescription = null,
                                                tint = if (state.isAway) {
                                                    starColors.awayStatus
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            )
                                        },
                                        onClick = {
                                            showTopBarMenu = false
                                            showAwayDialog = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.nickname_edit_title)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Badge,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        onClick = {
                                            showTopBarMenu = false
                                            showNicknameDialog = true
                                        },
                                    )
                                    if (userPreferences.voiceOverlayEnabled) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.overlay_toggle_action)) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.FitScreen,
                                                    contentDescription = null,
                                                    tint = if (state.overlayVisible) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                )
                                            },
                                            onClick = {
                                                showTopBarMenu = false
                                                onToggleOverlayVisibility()
                                            },
                                        )
                                    }
                                    HorizontalDivider(color = starColors.borderSubtle)
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.nav_settings)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Settings,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        onClick = {
                                            showTopBarMenu = false
                                            showSettingsSheet = true
                                        },
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    if (userPreferences.confirmDisconnect) {
                                        showDisconnectConfirm = true
                                    } else {
                                        onDisconnect()
                                    }
                                },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = stringResource(R.string.action_disconnect),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    PrimaryTabRow(
                        selectedTabIndex = pagerState.currentPage,
                        containerColor = starColors.panel,
                    ) {
                        Tab(
                            selected = pagerState.currentPage == 0,
                            onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                            icon = { Icon(Icons.Filled.AccountTree, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            text = { Text(stringResource(R.string.tab_channels), maxLines = 1) },
                        )
                        Tab(
                            selected = pagerState.currentPage == 1,
                            onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                            icon = {
                                Box {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                    if (state.totalUnreadChat > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                    }
                                }
                            },
                            text = { Text(stringResource(R.string.tab_chat), maxLines = 1) },
                        )
                        Tab(
                            selected = pagerState.currentPage == 2,
                            onClick = { scope.launch { pagerState.animateScrollToPage(2) } },
                            icon = {
                                Box {
                                    Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                    if (state.snapshot.activeStreams.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(starColors.liveBadge),
                                        )
                                    }
                                }
                            },
                            text = { Text(stringResource(R.string.tab_streams), maxLines = 1) },
                        )
                    }
                }
            }
        },
        bottomBar = {
            VoiceControlDock(
                state = state,
                pttHapticsEnabled = userPreferences.pttHapticFeedback,
                onMicrophoneModeChanged = onMicrophoneModeChanged,
                onPushToTalkChanged = onPushToTalkChanged,
                onVadThresholdChanged = onVadThresholdChanged,
                onSuppressionModeChanged = onSuppressionModeChanged,
                onPlaybackMutedChange = onPlaybackMutedChange,
                onAudioRouteSelected = onAudioRouteSelected,
                onOpenCameraDialog = onOpenCameraDialog,
                onStopCamera = onStopCamera,
                onOpenScreenDialog = onOpenScreenDialog,
                onStopScreen = onStopScreen,
            )
        },
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) { page ->
            when (page) {
                0 -> ChannelsTab(
                    state = state,
                    compactMode = userPreferences.compactChannelList,
                    singleTapJoin = userPreferences.singleTapJoinChannel,
                    confirmChannelSwitchWhenOccupied = userPreferences.confirmChannelSwitchWhenOccupied,
                    onJoinChannel = onJoinChannel,
                    onSubscribeChannel = onSubscribeChannel,
                    onUnsubscribeChannel = onUnsubscribeChannel,
                    onSubscribeAllChannels = onSubscribeAllChannels,
                    onRequestClientInfo = onRequestClientInfo,
                    onAddServerGroup = onAddServerGroup,
                    onRemoveServerGroup = onRemoveServerGroup,
                    onSetChannelGroup = onSetChannelGroup,
                    onClearRankError = onClearRankError,
                    onParticipantMutedChange = onParticipantMutedChange,
                    onParticipantVolumeChange = onParticipantVolumeChange,
                    onWatchStream = { clientId, streamId ->
                        onWatchStream(clientId, streamId)
                        scope.launch { pagerState.animateScrollToPage(2) }
                    },
                    onOpenDirectMessage = { participant ->
                        chatTarget = ChatTarget.PRIVATE
                        directPeerId = participant.id
                        scope.launch { pagerState.animateScrollToPage(1) }
                    },
                    onPokeClient = onPokeClient,
                    onKickClient = onKickClient,
                    onShowFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                )

                1 -> ChatTab(
                    state = state,
                    selectedTarget = chatTarget,
                    selectedDirectPeerId = directPeerId,
                    onSelectTarget = { chatTarget = it },
                    onSelectDirectPeer = { directPeerId = it },
                    onSendMessage = onSendChatMessage,
                    onMarkRead = onMarkChatRead,
                )

                2 -> StreamsTab(
                    state = state,
                    webRtcManager = webRtcManager,
                    onOpenCameraDialog = onOpenCameraDialog,
                    onStopCamera = onStopCamera,
                    onOpenScreenDialog = onOpenScreenDialog,
                    onStopScreen = onStopScreen,
                    onSwitchCamera = onSwitchCamera,
                    onWatchStream = onWatchStream,
                    onStopWatchingStream = onStopWatchingStream,
                    onOpenFullscreen = onOpenFullscreen,
                    onAcceptViewer = onAcceptViewer,
                    onRejectViewer = onRejectViewer,
                    onToggleAutoAcceptViewers = onToggleAutoAcceptViewers,
                )
            }
        }
    }

    // Incoming Poke Alert
    state.pendingPokes.firstOrNull()?.let { poke ->
        AlertDialog(
            onDismissRequest = { onDismissPoke(poke.id) },
            containerColor = starColors.panel,
            icon = {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = starColors.awayStatus,
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.poke_received_title, poke.senderName),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = poke.message.ifBlank { stringResource(R.string.poke_empty_message) },
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                Button(onClick = { onDismissPoke(poke.id) }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showDisconnectConfirm) {
        AlertDialog(
            onDismissRequest = { showDisconnectConfirm = false },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.disconnect_confirm_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(stringResource(R.string.disconnect_confirm_body, state.displayServerName.ifBlank { state.serverLabel.orEmpty() }))
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDisconnectConfirm = false
                        onDisconnect()
                    },
                ) { Text(stringResource(R.string.action_disconnect)) }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showAwayDialog) {
        var awayEnabled by remember { mutableStateOf(state.isAway) }
        var awayMsg by remember { mutableStateOf(state.awayMessage) }
        AlertDialog(
            onDismissRequest = { showAwayDialog = false },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.away_set_title), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.away_toggle_label))
                        Switch(checked = awayEnabled, onCheckedChange = { awayEnabled = it })
                    }
                    if (awayEnabled) {
                        OutlinedTextField(
                            value = awayMsg,
                            onValueChange = { awayMsg = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(stringResource(R.string.away_message_hint)) },
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showAwayDialog = false
                    onSetAway(awayEnabled, awayMsg)
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAwayDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showNicknameDialog) {
        var nick by remember { mutableStateOf(ownParticipant?.nickname ?: userPreferences.defaultNickname) }
        AlertDialog(
            onDismissRequest = { showNicknameDialog = false },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.nickname_edit_title), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nick,
                    onValueChange = { nick = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.field_nickname)) },
                )
            },
            confirmButton = {
                Button(
                    enabled = nick.trim().length in 3..30,
                    onClick = {
                        showNicknameDialog = false
                        onChangeNickname(nick.trim())
                    },
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showNicknameDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showProfileSheet && ownParticipant != null) {
        val clipboard = LocalClipboardManager.current
        val copiedMsg = stringResource(R.string.action_copied)
        val key = ownParticipant.audioControlKey()
        val audioSettings = state.participantAudioSettings[key] ?: ParticipantAudioSettings()
        ModalBottomSheet(
            onDismissRequest = { showProfileSheet = false },
            containerColor = starColors.panel,
        ) {
            ParticipantDetailsSheetContent(
                participant = ownParticipant,
                state = state,
                isOwn = true,
                audioSettings = audioSettings,
                onCopyUid = {
                    clipboard.setText(AnnotatedString(ownParticipant.uniqueIdentifier))
                    scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                },
                onAddServerGroup = onAddServerGroup,
                onRemoveServerGroup = onRemoveServerGroup,
                onSetChannelGroup = onSetChannelGroup,
                onClearRankError = onClearRankError,
                onEditNickname = {
                    showProfileSheet = false
                    showNicknameDialog = true
                },
                onOpenAway = {
                    showProfileSheet = false
                    showAwayDialog = true
                },
            )
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            containerColor = starColors.canvas,
        ) {
            SettingsScreen(
                preferences = userPreferences,
                suppressionMode = state.suppressionMode,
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
                onShowFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
