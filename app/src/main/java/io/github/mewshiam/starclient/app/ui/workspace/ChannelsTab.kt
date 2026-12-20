package io.github.mewshiam.starclient.app.ui.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.ScreenShare
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HeadsetOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.mewshiam.starclient.app.R
import io.github.mewshiam.starclient.app.service.ParticipantAudioSettings
import io.github.mewshiam.starclient.app.service.TeamSpeakServiceState
import io.github.mewshiam.starclient.app.service.audioControlKey
import io.github.mewshiam.starclient.app.ui.components.LtrText
import io.github.mewshiam.starclient.app.ui.components.ParticipantAvatar
import io.github.mewshiam.starclient.app.ui.components.localizedTitle
import io.github.mewshiam.starclient.app.ui.theme.LocalStarColors
import io.github.mewshiam.starclient.protocol.ChannelSpacer
import io.github.mewshiam.starclient.protocol.ChannelSpacerStyle
import io.github.mewshiam.starclient.protocol.ChannelTree
import io.github.mewshiam.starclient.protocol.SessionSnapshot
import io.github.mewshiam.starclient.protocol.Ts3Channel
import io.github.mewshiam.starclient.protocol.Ts3Group
import io.github.mewshiam.starclient.protocol.Ts3Participant
import io.github.mewshiam.starclient.protocol.parseChannelSpacer
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChannelsTab(
    state: TeamSpeakServiceState,
    compactMode: Boolean,
    singleTapJoin: Boolean,
    confirmChannelSwitchWhenOccupied: Boolean = true,
    onJoinChannel: (Int, String) -> Unit,
    onSubscribeChannel: (Int) -> Unit,
    onUnsubscribeChannel: (Int) -> Unit,
    onSubscribeAllChannels: () -> Unit,
    onRequestClientInfo: (Int) -> Unit,
    onAddServerGroup: (Int, Int) -> Unit,
    onRemoveServerGroup: (Int, Int) -> Unit,
    onSetChannelGroup: (Int, Int, Int) -> Unit,
    onClearRankError: () -> Unit,
    onParticipantMutedChange: (String, Boolean) -> Unit,
    onParticipantVolumeChange: (String, Int) -> Unit,
    onWatchStream: (Int, String) -> Unit,
    onOpenDirectMessage: (Ts3Participant) -> Unit,
    onPokeClient: (Int, String) -> Unit,
    onKickClient: (Int, Boolean, String) -> Unit,
    onShowFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val starColors = LocalStarColors.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var filterQuery by rememberSaveable { mutableStateOf("") }
    val collapsedChannelIds = remember { mutableStateMapOf<Int, Boolean>() }
    var passwordPromptChannel by remember { mutableStateOf<Ts3Channel?>(null) }
    var pendingSwitchChannel by remember { mutableStateOf<Ts3Channel?>(null) }
    var actionChannel by remember { mutableStateOf<Ts3Channel?>(null) }
    var selectedParticipant by remember { mutableStateOf<Ts3Participant?>(null) }
    var pokeTarget by remember { mutableStateOf<Ts3Participant?>(null) }

    val executeJoin: (Ts3Channel) -> Unit = { channel ->
        if (channel.id != state.snapshot.currentChannelId) {
            if (channel.hasPassword) {
                passwordPromptChannel = channel
            } else {
                onJoinChannel(channel.id, "")
            }
        }
    }
    val requestJoin: (Ts3Channel) -> Unit = { channel ->
        if (channel.id != state.snapshot.currentChannelId) {
            if (shouldConfirmChannelSwitch(confirmChannelSwitchWhenOccupied, state.snapshot, channel.id)) {
                pendingSwitchChannel = channel
            } else {
                executeJoin(channel)
            }
        }
    }

    val channelRows = remember(state.snapshot.channels) {
        ChannelTree.flatten(state.snapshot.channels)
    }

    val participantsByChannel = remember(state.snapshot.participants) {
        state.snapshot.participants.groupBy { it.channelId }
    }

    val query = filterQuery.trim().lowercase()
    val visibleRows = remember(channelRows, participantsByChannel, query, collapsedChannelIds.toMap()) {
        if (query.isNotEmpty()) {
            channelRows.filter { row ->
                val label = parseChannelSpacer(row.channel.name)?.text ?: row.channel.name
                label.lowercase().contains(query) ||
                    (participantsByChannel[row.channel.id]?.any {
                        it.nickname.lowercase().contains(query)
                    } == true)
            }
        } else {
            val hiddenParents = mutableSetOf<Int>()
            val result = mutableListOf<io.github.mewshiam.starclient.protocol.ChannelRow>()
            for (row in channelRows) {
                if (row.channel.parentId in hiddenParents) {
                    hiddenParents.add(row.channel.id)
                    continue
                }
                result.add(row)
                if (collapsedChannelIds[row.channel.id] == true) {
                    hiddenParents.add(row.channel.id)
                }
            }
            result
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Search + Jump to My Channel bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                placeholder = {
                    Text(
                        text = stringResource(R.string.channels_search_hint),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (filterQuery.isNotEmpty()) {
                        IconButton(onClick = { filterQuery = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                },
            )

            IconButton(
                onClick = onSubscribeAllChannels,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Visibility,
                    contentDescription = stringResource(R.string.channels_subscribe_all),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }

            state.snapshot.currentChannelId?.let { ownChannelId ->
                AssistChip(
                    onClick = {
                        filterQuery = ""
                        collapsedChannelIds.remove(ownChannelId)
                        val idx = visibleRows.indexOfFirst { it.channel.id == ownChannelId }
                        if (idx >= 0) {
                            scope.launch { listState.animateScrollToItem(idx) }
                        }
                    },
                    label = { Text(stringResource(R.string.channels_jump_to_mine), maxLines = 1) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }

        state.channelError?.let { err ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer,
            ) {
                Text(
                    text = err,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        if (visibleRows.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.channels_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (compactMode) 2.dp else 4.dp),
            ) {
                visibleRows.forEach { row ->
                    val channel = row.channel
                    val isCurrent = channel.id == state.snapshot.currentChannelId
                    val isCollapsed = collapsedChannelIds[channel.id] == true
                    val spacer = parseChannelSpacer(channel.name)
                    val channelLabel = spacer?.text ?: channel.name
                    val channelParticipants = participantsByChannel[channel.id].orEmpty()
                    val filteredParticipants = if (query.isEmpty()) {
                        channelParticipants
                    } else {
                        channelParticipants.filter {
                            it.nickname.lowercase().contains(query) ||
                                channelLabel.lowercase().contains(query)
                        }
                    }

                    item(key = "ch_${channel.id}") {
                        val indentDp = (row.depth.coerceAtMost(6) * 16).dp
                        val hasChildren = channelRows.any { it.channel.parentId == channel.id } || filteredParticipants.isNotEmpty()
                        val joinAction = { requestJoin(channel) }

                        if (spacer != null) {
                            val isTextSpacer = spacer.style == ChannelSpacerStyle.START ||
                                spacer.style == ChannelSpacerStyle.CENTER ||
                                spacer.style == ChannelSpacerStyle.END
                            ChannelSpacerRow(
                                spacer = spacer,
                                compactMode = compactMode,
                                hasChildren = hasChildren,
                                isCollapsed = isCollapsed,
                                participantCount = filteredParticipants.size,
                                isCurrent = isCurrent,
                                isSubscribed = channel.isSubscribed || isCurrent,
                                modifier = Modifier.padding(start = indentDp),
                                onToggleCollapse = {
                                    if (isTextSpacer) {
                                        if (singleTapJoin) {
                                            joinAction()
                                        } else if (hasChildren) {
                                            collapsedChannelIds[channel.id] = !isCollapsed
                                        } else {
                                            joinAction()
                                        }
                                    } else if (hasChildren) {
                                        collapsedChannelIds[channel.id] = !isCollapsed
                                    }
                                },
                                onDoubleClick = {
                                    if (isTextSpacer || hasChildren) joinAction()
                                },
                                onLongClick = { actionChannel = channel },
                            )
                            return@item
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = indentDp)
                                .clip(RoundedCornerShape(10.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (singleTapJoin) {
                                            joinAction()
                                        } else if (hasChildren) {
                                            collapsedChannelIds[channel.id] = !isCollapsed
                                        } else {
                                            joinAction()
                                        }
                                    },
                                    onDoubleClick = { joinAction() },
                                    onLongClick = { actionChannel = channel },
                                ),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                starColors.panel.copy(alpha = 0.65f)
                            },
                            border = if (isCurrent) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                            } else null,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = 10.dp,
                                        vertical = if (compactMode) 6.dp else 9.dp,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (hasChildren && !singleTapJoin) {
                                    Icon(
                                        imageVector = if (isCollapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (hasChildren) Icons.Filled.FolderOpen else Icons.Filled.Tag,
                                        contentDescription = null,
                                        tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }

                                Text(
                                    text = channel.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )

                                if (!channel.isSubscribed && !isCurrent) {
                                    Icon(
                                        imageVector = Icons.Outlined.VisibilityOff,
                                        contentDescription = stringResource(R.string.channel_not_subscribed_badge),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(14.dp),
                                    )
                                }

                                if (channel.hasPassword) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = starColors.awayStatus,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }

                                if (filteredParticipants.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = starColors.cardElevated,
                                    ) {
                                        LtrText(
                                            text = filteredParticipants.size.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { actionChannel = channel },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (!isCollapsed || query.isNotEmpty()) {
                        items(filteredParticipants, key = { "p_${channel.id}_${it.id}" }) { participant ->
                            val isOwn = participant.id == state.snapshot.ownClientId
                            val isSpeaking = participant.isTalking ||
                                (participant.id in state.activeSpeakerIds) ||
                                (isOwn && state.isSelfSpeaking)
                            val audioSettings = state.participantAudioSettings[participant.audioControlKey()]
                                ?: ParticipantAudioSettings()
                            val participantStreams = state.snapshot.activeStreams.filter { it.clientId == participant.id }
                            val rankSummary = remember(
                                participant.serverGroupIds,
                                participant.channelGroupId,
                                state.snapshot.serverGroups,
                                state.snapshot.channelGroups,
                            ) {
                                summarizeParticipantRanks(participant, state.snapshot)
                            }
                            val indentDp = ((row.depth.coerceAtMost(6) + 1) * 16).dp

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = indentDp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedParticipant = participant },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSpeaking) {
                                    starColors.voiceActiveContainer.copy(alpha = 0.55f)
                                } else {
                                    starColors.card.copy(alpha = 0.72f)
                                },
                                border = if (isSpeaking) {
                                    BorderStroke(1.dp, starColors.voiceActive.copy(alpha = 0.65f))
                                } else null,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = 10.dp,
                                            vertical = if (compactMode) 5.dp else 7.dp,
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    ParticipantAvatar(
                                        nickname = participant.nickname,
                                        isTalking = isSpeaking,
                                        isAway = participant.isAway,
                                        isMuted = participant.isInputMuted || audioSettings.muted,
                                        size = if (compactMode) 28.dp else 34.dp,
                                    )

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = participant.nickname,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSpeaking || isOwn) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isSpeaking) starColors.voiceActive else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (isOwn) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.participant_you),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                        }
                                        if (participant.isAway && participant.awayMessage.isNotBlank()) {
                                            Text(
                                                text = participant.awayMessage,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = starColors.awayStatus,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        } else if (audioSettings.muted || audioSettings.volumePercent != 100) {
                                            Text(
                                                text = if (audioSettings.muted) {
                                                    stringResource(R.string.participant_muted_local)
                                                } else {
                                                    "${audioSettings.volumePercent}%"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        } else if (rankSummary.isNotBlank()) {
                                            Text(
                                                text = rankSummary,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    if (isSpeaking) {
                                        Icon(
                                            imageVector = Icons.Outlined.GraphicEq,
                                            contentDescription = stringResource(R.string.participant_speaking),
                                            tint = starColors.voiceActive,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }

                                    // Stream live badges
                                    participantStreams.forEach { stream ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = starColors.liveBadge.copy(alpha = 0.18f),
                                            border = BorderStroke(1.dp, starColors.liveBadge.copy(alpha = 0.6f)),
                                            modifier = Modifier.clickable {
                                                if (!isOwn) onWatchStream(participant.id, stream.streamId)
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (stream.isScreenOrWindow) {
                                                    Icons.AutoMirrored.Outlined.ScreenShare
                                                } else {
                                                    Icons.Filled.Videocam
                                                },
                                                contentDescription = stringResource(R.string.participant_watch_stream, stream.localizedTitle()),
                                                tint = starColors.liveBadge,
                                                modifier = Modifier
                                                    .padding(horizontal = 7.dp, vertical = 4.dp)
                                                    .size(15.dp),
                                            )
                                        }
                                    }

                                    if (participant.isInputMuted) {
                                        Icon(
                                            imageVector = Icons.Filled.MicOff,
                                            contentDescription = null,
                                            tint = starColors.mutedWarning,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    if (participant.isOutputMuted) {
                                        Icon(
                                            imageVector = Icons.Filled.HeadsetOff,
                                            contentDescription = null,
                                            tint = starColors.mutedWarning,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    if (audioSettings.muted) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.VolumeOff,
                                            contentDescription = null,
                                            tint = starColors.awayStatus,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingSwitchChannel?.let { channel ->
        val others = otherParticipantsInCurrentChannel(state.snapshot)
        val targetName = parseChannelSpacer(channel.name)?.text?.ifBlank { channel.name } ?: channel.name
        AlertDialog(
            onDismissRequest = { pendingSwitchChannel = null },
            containerColor = starColors.panel,
            title = {
                Text(
                    text = stringResource(R.string.channel_switch_confirm_title),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = when (others.size) {
                        1 -> stringResource(
                            R.string.channel_switch_confirm_body_one,
                            others.first().nickname,
                            targetName,
                        )
                        in 2..Int.MAX_VALUE -> stringResource(
                            R.string.channel_switch_confirm_body_many,
                            others.size,
                            targetName,
                        )
                        else -> stringResource(
                            R.string.channel_switch_confirm_body_fallback,
                            targetName,
                        )
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingSwitchChannel = null
                        executeJoin(channel)
                    },
                ) {
                    Text(stringResource(R.string.channel_switch_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingSwitchChannel = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    passwordPromptChannel?.let { channel ->
        var password by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { passwordPromptChannel = null },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.channel_password_title), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.channel_password_label, channel.name))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val targetId = channel.id
                    passwordPromptChannel = null
                    onJoinChannel(targetId, password)
                }) {
                    Text(stringResource(R.string.channel_join))
                }
            },
            dismissButton = {
                TextButton(onClick = { passwordPromptChannel = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    actionChannel?.let { targetChannel ->
        val channel = state.snapshot.channels.firstOrNull { it.id == targetChannel.id } ?: targetChannel
        val isCurrent = channel.id == state.snapshot.currentChannelId
        val spacer = parseChannelSpacer(channel.name)
        val displayTitle = spacer?.text?.ifBlank { channel.name } ?: channel.name
        val isSubscribed = channel.isSubscribed || isCurrent

        ModalBottomSheet(
            onDismissRequest = { actionChannel = null },
            containerColor = starColors.panel,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tag,
                        contentDescription = null,
                        tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isCurrent) {
                                stringResource(R.string.channel_already_joined)
                            } else if (isSubscribed) {
                                stringResource(R.string.channel_subscribed_badge)
                            } else {
                                stringResource(R.string.channel_not_subscribed_badge)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (channel.hasPassword) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = starColors.awayStatus,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                if (channel.topic.isNotBlank()) {
                    Text(
                        text = channel.topic,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (channel.neededTalkPower > 0) {
                    Text(
                        text = stringResource(R.string.channel_needed_talk_power, channel.neededTalkPower),
                        style = MaterialTheme.typography.labelMedium,
                        color = starColors.awayStatus,
                    )
                }

                HorizontalDivider(color = starColors.borderSubtle)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        enabled = !isCurrent,
                        onClick = {
                            actionChannel = null
                            requestJoin(channel)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.channel_join), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = {
                            val targetId = channel.id
                            val currentlySub = channel.isSubscribed
                            actionChannel = null
                            if (currentlySub) {
                                onUnsubscribeChannel(targetId)
                            } else {
                                onSubscribeChannel(targetId)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (isSubscribed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (isSubscribed) R.string.channel_unsubscribe else R.string.channel_subscribe,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    selectedParticipant?.let { participant ->
        val currentParticipant = state.snapshot.participants.firstOrNull { it.id == participant.id } ?: participant
        LaunchedEffect(currentParticipant.id) {
            onRequestClientInfo(currentParticipant.id)
        }
        val isOwn = currentParticipant.id == state.snapshot.ownClientId
        val key = currentParticipant.audioControlKey()
        val audioSettings = state.participantAudioSettings[key] ?: ParticipantAudioSettings()
        val streams = state.snapshot.activeStreams.filter { it.clientId == currentParticipant.id }
        val clipboard = LocalClipboardManager.current
        val copiedMsg = stringResource(R.string.action_copied)

        ModalBottomSheet(
            onDismissRequest = { selectedParticipant = null },
            containerColor = starColors.panel,
        ) {
            ParticipantDetailsSheetContent(
                participant = currentParticipant,
                state = state,
                isOwn = isOwn,
                audioSettings = audioSettings,
                onCopyUid = {
                    clipboard.setText(AnnotatedString(currentParticipant.uniqueIdentifier))
                    onShowFeedback(copiedMsg)
                },
                onAddServerGroup = onAddServerGroup,
                onRemoveServerGroup = onRemoveServerGroup,
                onSetChannelGroup = onSetChannelGroup,
                onClearRankError = onClearRankError,
                onParticipantVolumeChange = { vol -> onParticipantVolumeChange(key, vol) },
                onParticipantMutedChange = { muted -> onParticipantMutedChange(key, muted) },
                onOpenDirectMessage = {
                    selectedParticipant = null
                    onOpenDirectMessage(currentParticipant)
                },
                onPokeClient = {
                    selectedParticipant = null
                    pokeTarget = currentParticipant
                },
                onWatchStream = { streamId ->
                    selectedParticipant = null
                    onWatchStream(currentParticipant.id, streamId)
                },
                onKickClient = { fromServer, reason ->
                    selectedParticipant = null
                    onKickClient(currentParticipant.id, fromServer, reason)
                },
                streams = streams,
            )
        }
    }

    pokeTarget?.let { target ->
        var msg by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pokeTarget = null },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.poke_dialog_title, target.nickname), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = msg,
                    onValueChange = { msg = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.poke_message_hint)) },
                )
            },
            confirmButton = {
                Button(onClick = {
                    val id = target.id
                    pokeTarget = null
                    onPokeClient(id, msg)
                }) {
                    Text(stringResource(R.string.chat_send))
                }
            },
            dismissButton = {
                TextButton(onClick = { pokeTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ParticipantDetailsSheetContent(
    participant: Ts3Participant,
    state: TeamSpeakServiceState,
    isOwn: Boolean,
    audioSettings: ParticipantAudioSettings,
    onCopyUid: () -> Unit,
    onAddServerGroup: ((Int, Int) -> Unit)? = null,
    onRemoveServerGroup: ((Int, Int) -> Unit)? = null,
    onSetChannelGroup: ((Int, Int, Int) -> Unit)? = null,
    onClearRankError: (() -> Unit)? = null,
    onParticipantVolumeChange: ((Int) -> Unit)? = null,
    onParticipantMutedChange: ((Boolean) -> Unit)? = null,
    onOpenDirectMessage: (() -> Unit)? = null,
    onPokeClient: (() -> Unit)? = null,
    onWatchStream: ((String) -> Unit)? = null,
    onKickClient: ((Boolean, String) -> Unit)? = null,
    onEditNickname: (() -> Unit)? = null,
    onOpenAway: (() -> Unit)? = null,
    streams: List<io.github.mewshiam.starclient.protocol.Ts6StreamInfo> = emptyList(),
) {
    val starColors = LocalStarColors.current
    val isSpeaking = participant.isTalking ||
        (participant.id in state.activeSpeakerIds) ||
        (isOwn && state.isSelfSpeaking)
    val (serverGroups, channelGroup) = remember(
        participant.serverGroupIds,
        participant.channelGroupId,
        state.snapshot.serverGroups,
        state.snapshot.channelGroups,
    ) {
        resolveParticipantGroups(participant, state.snapshot)
    }
    var showManageRanksDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ParticipantAvatar(
                nickname = participant.nickname,
                isTalking = isSpeaking,
                isAway = participant.isAway,
                isMuted = participant.isInputMuted || audioSettings.muted,
                size = 46.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = participant.nickname,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (isOwn) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.participant_you),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (participant.uniqueIdentifier.isNotBlank()) {
                    LtrText(
                        text = participant.uniqueIdentifier,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (participant.uniqueIdentifier.isNotBlank()) {
                IconButton(onClick = onCopyUid) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null)
                }
            }
        }

        // Ranks (Server Groups & Channel Group)
        HorizontalDivider(color = starColors.borderSubtle)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.participant_server_groups),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (onAddServerGroup != null || onRemoveServerGroup != null || onSetChannelGroup != null) {
                    TextButton(
                        onClick = {
                            onClearRankError?.invoke()
                            showManageRanksDialog = true
                        },
                        enabled = participant.databaseId > 0,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.participant_manage_ranks),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            val displayServerGroups = serverGroups.mapNotNull { it.name.takeIf(String::isNotBlank) }
                .ifEmpty { participant.serverGroupIds.map { "#$it" } }
            if (displayServerGroups.isEmpty()) {
                Text(
                    text = stringResource(R.string.participant_no_groups),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    displayServerGroups.forEach { groupName ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        ) {
                            Text(
                                text = groupName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            if (channelGroup != null && channelGroup.name.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.participant_channel_group),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = starColors.cardElevated,
                    ) {
                        Text(
                            text = channelGroup.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }

        // Client Metadata
        HorizontalDivider(color = starColors.borderSubtle)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ParticipantDetailRow(
                label = stringResource(R.string.participant_talk_power),
                value = participant.talkPower.toString(),
            )
            if (participant.id > 0 || participant.databaseId > 0) {
                ParticipantDetailRow(
                    label = stringResource(R.string.participant_client_db_id),
                    value = "#${participant.id} / #${participant.databaseId}",
                )
            }
            if (participant.countryCode.isNotBlank()) {
                ParticipantDetailRow(
                    label = stringResource(R.string.participant_country),
                    value = participant.countryCode,
                )
            }
            val versionLabel = listOf(participant.version, participant.platform)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (versionLabel.isNotBlank()) {
                ParticipantDetailRow(
                    label = stringResource(R.string.participant_version),
                    value = versionLabel,
                )
            }
            if (participant.totalConnections > 0) {
                ParticipantDetailRow(
                    label = stringResource(R.string.participant_connections),
                    value = participant.totalConnections.toString(),
                )
            }
            if (participant.description.isNotBlank()) {
                ParticipantDetailRow(
                    label = stringResource(R.string.participant_description),
                    value = participant.description,
                )
            }
        }

        if (isOwn && (onEditNickname != null || onOpenAway != null)) {
            HorizontalDivider(color = starColors.borderSubtle)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                onEditNickname?.let { editNick ->
                    OutlinedButton(
                        onClick = editNick,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.nickname_edit_title), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                onOpenAway?.let { openAway ->
                    OutlinedButton(
                        onClick = openAway,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.away_set_title), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        if (!isOwn && onParticipantVolumeChange != null && onParticipantMutedChange != null) {
            HorizontalDivider(color = starColors.borderSubtle)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.participant_volume_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LtrText(
                        text = "${audioSettings.volumePercent}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = { onParticipantVolumeChange(100) }) {
                        Text(stringResource(R.string.participant_reset_volume))
                    }
                }
            }
            Slider(
                value = audioSettings.volumePercent.toFloat(),
                onValueChange = { value ->
                    val stepped = (value / 5f).roundToInt() * 5
                    onParticipantVolumeChange(stepped)
                },
                valueRange = 0f..200f,
                steps = 39,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onParticipantMutedChange(!audioSettings.muted) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (audioSettings.muted) {
                            Icons.AutoMirrored.Outlined.VolumeUp
                        } else {
                            Icons.AutoMirrored.Outlined.VolumeOff
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (audioSettings.muted) R.string.participant_unmute_local else R.string.participant_mute_local,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                onOpenDirectMessage?.let { openDm ->
                    OutlinedButton(
                        onClick = openDm,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.participant_send_dm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                onPokeClient?.let { poke ->
                    OutlinedButton(
                        onClick = poke,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.participant_poke), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                streams.firstOrNull()?.let { stream ->
                    onWatchStream?.let { watch ->
                        Button(
                            onClick = { watch(stream.streamId) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.participant_watch_stream, stream.localizedTitle()),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            val kickDefault = stringResource(R.string.kick_reason_default)
            onKickClient?.let { kick ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = { kick(false, kickDefault) },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.participant_kick_channel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(
                        onClick = { kick(true, kickDefault) },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.participant_kick_server), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }

    if (showManageRanksDialog) {
        var rankFilter by remember { mutableStateOf("") }
        val assignableServerGroups = remember(state.snapshot.serverGroups) {
            assignableGroups(state.snapshot.serverGroups)
        }
        val assignableChannelGroups = remember(state.snapshot.channelGroups) {
            assignableGroups(state.snapshot.channelGroups)
        }
        val filterLower = rankFilter.trim().lowercase()
        val filteredServerGroups = remember(assignableServerGroups, filterLower) {
            if (filterLower.isEmpty()) {
                assignableServerGroups
            } else {
                assignableServerGroups.filter {
                    it.name.lowercase().contains(filterLower) || it.id.toString().contains(filterLower)
                }
            }
        }
        val filteredChannelGroups = remember(assignableChannelGroups, filterLower) {
            if (filterLower.isEmpty()) {
                assignableChannelGroups
            } else {
                assignableChannelGroups.filter {
                    it.name.lowercase().contains(filterLower) || it.id.toString().contains(filterLower)
                }
            }
        }

        AlertDialog(
            onDismissRequest = {
                onClearRankError?.invoke()
                showManageRanksDialog = false
            },
            containerColor = starColors.panel,
            title = {
                Text(
                    text = stringResource(R.string.ranks_dialog_title, participant.nickname),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (participant.databaseId <= 0) {
                        Text(
                            text = stringResource(R.string.ranks_unavailable_dbid),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        state.rankError?.let { err ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }

                        OutlinedTextField(
                            value = rankFilter,
                            onValueChange = { rankFilter = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.ranks_search_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            trailingIcon = {
                                if (rankFilter.isNotEmpty()) {
                                    IconButton(onClick = { rankFilter = "" }, modifier = Modifier.size(24.dp)) {
                                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                    }
                                }
                            },
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            if (filteredServerGroups.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.ranks_server_section),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                                filteredServerGroups.forEach { group ->
                                    val hasGroup = group.id in participant.serverGroupIds
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                if (hasGroup) {
                                                    onRemoveServerGroup?.invoke(group.id, participant.databaseId)
                                                } else {
                                                    onAddServerGroup?.invoke(group.id, participant.databaseId)
                                                }
                                            }
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Checkbox(
                                            checked = hasGroup,
                                            onCheckedChange = { checked ->
                                                if (checked) {
                                                    onAddServerGroup?.invoke(group.id, participant.databaseId)
                                                } else {
                                                    onRemoveServerGroup?.invoke(group.id, participant.databaseId)
                                                }
                                            },
                                        )
                                        Text(
                                            text = group.name.ifBlank { "#${group.id}" },
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }

                            if (filteredChannelGroups.isNotEmpty() && participant.channelId > 0) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.ranks_channel_section),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                                filteredChannelGroups.forEach { group ->
                                    val selected = participant.channelGroupId == group.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                onSetChannelGroup?.invoke(
                                                    participant.channelId,
                                                    group.id,
                                                    participant.databaseId,
                                                )
                                            }
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        RadioButton(
                                            selected = selected,
                                            onClick = {
                                                onSetChannelGroup?.invoke(
                                                    participant.channelId,
                                                    group.id,
                                                    participant.databaseId,
                                                )
                                            },
                                        )
                                        Text(
                                            text = group.name.ifBlank { "#${group.id}" },
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearRankError?.invoke()
                        showManageRanksDialog = false
                    },
                ) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

internal fun assignableGroups(groups: Map<Int, Ts3Group>): List<Ts3Group> {
    val normal = groups.values.filter { it.type == 1 }
    val candidates = normal.ifEmpty { groups.values.toList() }
    return candidates.sortedWith(compareBy<Ts3Group> { it.sortId }.thenBy { it.id })
}

@Composable
private fun ParticipantDetailRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun resolveParticipantGroups(
    participant: Ts3Participant,
    snapshot: SessionSnapshot,
): Pair<List<Ts3Group>, Ts3Group?> {
    val serverGroups = participant.serverGroupIds
        .mapNotNull { id -> snapshot.serverGroups[id] }
        .sortedWith(compareBy<Ts3Group> { it.sortId }.thenBy { it.id })
    val channelGroup = snapshot.channelGroups[participant.channelGroupId]
    return serverGroups to channelGroup
}

private fun summarizeParticipantRanks(
    participant: Ts3Participant,
    snapshot: SessionSnapshot,
): String {
    val (serverGroups, channelGroup) = resolveParticipantGroups(participant, snapshot)
    val named = serverGroups
        .map { it.name.trim() }
        .filter { it.isNotEmpty() }
    val picked = named.take(2)
    val remainder = named.size - picked.size
    val sgSummary = when {
        picked.isEmpty() -> ""
        remainder > 0 -> "${picked.joinToString(" · ")} +$remainder"
        else -> picked.joinToString(" · ")
    }
    if (sgSummary.isNotEmpty()) return sgSummary
    return channelGroup?.name?.trim().orEmpty()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelSpacerRow(
    spacer: ChannelSpacer,
    compactMode: Boolean,
    hasChildren: Boolean,
    isCollapsed: Boolean,
    participantCount: Int,
    isCurrent: Boolean,
    isSubscribed: Boolean,
    modifier: Modifier = Modifier,
    onToggleCollapse: () -> Unit,
    onDoubleClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val starColors = LocalStarColors.current
    val isTextSpacer = spacer.style == ChannelSpacerStyle.START ||
        spacer.style == ChannelSpacerStyle.CENTER ||
        spacer.style == ChannelSpacerStyle.END
    val isInteractive = isTextSpacer || hasChildren || spacer.style != ChannelSpacerStyle.EMPTY
    val clickableModifier = if (isInteractive) {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = onToggleCollapse,
                onDoubleClick = onDoubleClick,
                onLongClick = onLongClick,
            )
    } else {
        modifier.fillMaxWidth()
    }

    if (spacer.style == ChannelSpacerStyle.EMPTY && !hasChildren) {
        Spacer(
            modifier = modifier
                .fillMaxWidth()
                .height(if (compactMode) 8.dp else 12.dp),
        )
        return
    }

    Row(
        modifier = clickableModifier.padding(
            horizontal = 8.dp,
            vertical = if (compactMode) 4.dp else 6.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (hasChildren) {
            Icon(
                imageVector = if (isCollapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                val textColor = if (isCurrent) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }

                when (spacer.style) {
                    ChannelSpacerStyle.SOLID_LINE -> {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f),
                        )
                    }

                    ChannelSpacerStyle.DOTTED_LINE -> SpacerRepeatedLine("· ", textColor)
                    ChannelSpacerStyle.DASH_DOT_LINE -> SpacerRepeatedLine("— · ", textColor)
                    ChannelSpacerStyle.DASH_DOT_DOT_LINE -> SpacerRepeatedLine("— · · ", textColor)
                    ChannelSpacerStyle.REPEAT -> SpacerRepeatedLine(spacer.text, textColor)
                    ChannelSpacerStyle.EMPTY -> Spacer(modifier = Modifier.height(6.dp))
                    ChannelSpacerStyle.START,
                    ChannelSpacerStyle.CENTER,
                    ChannelSpacerStyle.END -> {
                        val align = when (spacer.style) {
                            ChannelSpacerStyle.CENTER -> TextAlign.Center
                            ChannelSpacerStyle.END -> TextAlign.End
                            else -> TextAlign.Start
                        }
                        Text(
                            text = spacer.text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor,
                            textAlign = align,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        if (!isSubscribed && isTextSpacer && !isCurrent) {
            Icon(
                imageVector = Icons.Outlined.VisibilityOff,
                contentDescription = stringResource(R.string.channel_not_subscribed_badge),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(13.dp),
            )
        }

        if (participantCount > 0) {
            Surface(
                shape = RoundedCornerShape(50),
                color = starColors.cardElevated,
            ) {
                LtrText(
                    text = participantCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun SpacerRepeatedLine(
    pattern: String,
    color: androidx.compose.ui.graphics.Color,
) {
    if (pattern.isEmpty()) return
    val repeated = remember(pattern) {
        buildString {
            while (length < 180) {
                append(pattern)
            }
        }
    }
    Text(
        text = repeated,
        style = MaterialTheme.typography.labelMedium,
        color = color.copy(alpha = 0.8f),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = Modifier.fillMaxWidth(),
    )
}
