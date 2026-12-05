package io.github.mewshiam.starclient.app.ui.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.ScreenShare
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HeadsetOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import io.github.mewshiam.starclient.protocol.Ts3Channel
import io.github.mewshiam.starclient.protocol.Ts3Participant
import io.github.mewshiam.starclient.protocol.parseChannelSpacer
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChannelsTab(
    state: TeamSpeakServiceState,
    compactMode: Boolean,
    singleTapJoin: Boolean,
    onJoinChannel: (Int, String) -> Unit,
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
    var selectedParticipant by remember { mutableStateOf<Ts3Participant?>(null) }
    var pokeTarget by remember { mutableStateOf<Ts3Participant?>(null) }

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
                        val joinAction = {
                            if (channel.hasPassword && !isCurrent) {
                                passwordPromptChannel = channel
                            } else {
                                onJoinChannel(channel.id, "")
                            }
                        }

                        if (spacer != null) {
                            ChannelSpacerRow(
                                spacer = spacer,
                                compactMode = compactMode,
                                hasChildren = hasChildren,
                                isCollapsed = isCollapsed,
                                participantCount = filteredParticipants.size,
                                isCurrent = isCurrent,
                                modifier = Modifier.padding(start = indentDp),
                                onToggleCollapse = {
                                    if (hasChildren && !singleTapJoin) {
                                        collapsedChannelIds[channel.id] = !isCollapsed
                                    } else if (hasChildren) {
                                        joinAction()
                                    }
                                },
                                onDoubleClick = {
                                    if (hasChildren) joinAction()
                                },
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
                                ),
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
                            }
                        }
                    }

                    if (!isCollapsed || query.isNotEmpty()) {
                        items(filteredParticipants, key = { "p_${channel.id}_${it.id}" }) { participant ->
                            val isOwn = participant.id == state.snapshot.ownClientId
                            val audioSettings = state.participantAudioSettings[participant.audioControlKey()]
                                ?: ParticipantAudioSettings()
                            val participantStreams = state.snapshot.activeStreams.filter { it.clientId == participant.id }
                            val indentDp = ((row.depth.coerceAtMost(6) + 1) * 16).dp

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = indentDp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedParticipant = participant },
                                color = starColors.card.copy(alpha = 0.72f),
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
                                        isTalking = participant.isTalking,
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
                                                fontWeight = if (participant.isTalking || isOwn) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (participant.isTalking) starColors.voiceActive else MaterialTheme.colorScheme.onSurface,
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
                                        }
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

    selectedParticipant?.let { participant ->
        val currentParticipant = state.snapshot.participants.firstOrNull { it.id == participant.id } ?: participant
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ParticipantAvatar(
                        nickname = currentParticipant.nickname,
                        isTalking = currentParticipant.isTalking,
                        isAway = currentParticipant.isAway,
                        isMuted = currentParticipant.isInputMuted || audioSettings.muted,
                        size = 44.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentParticipant.nickname,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (currentParticipant.uniqueIdentifier.isNotBlank()) {
                            LtrText(
                                text = currentParticipant.uniqueIdentifier,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (currentParticipant.uniqueIdentifier.isNotBlank()) {
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(currentParticipant.uniqueIdentifier))
                            onShowFeedback(copiedMsg)
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null)
                        }
                    }
                }

                if (!isOwn) {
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
                            TextButton(onClick = { onParticipantVolumeChange(key, 100) }) {
                                Text(stringResource(R.string.participant_reset_volume))
                            }
                        }
                    }
                    Slider(
                        value = audioSettings.volumePercent.toFloat(),
                        onValueChange = { value ->
                            val stepped = (value / 5f).roundToInt() * 5
                            onParticipantVolumeChange(key, stepped)
                        },
                        valueRange = 0f..200f,
                        steps = 39,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onParticipantMutedChange(key, !audioSettings.muted) },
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
                        OutlinedButton(
                            onClick = {
                                selectedParticipant = null
                                onOpenDirectMessage(currentParticipant)
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.participant_send_dm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedParticipant = null
                                pokeTarget = currentParticipant
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.participant_poke), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        streams.firstOrNull()?.let { stream ->
                            Button(
                                onClick = {
                                    selectedParticipant = null
                                    onWatchStream(currentParticipant.id, stream.streamId)
                                },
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

                    val kickDefault = stringResource(R.string.kick_reason_default)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            onClick = {
                                selectedParticipant = null
                                onKickClient(currentParticipant.id, false, kickDefault)
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.participant_kick_channel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(
                            onClick = {
                                selectedParticipant = null
                                onKickClient(currentParticipant.id, true, kickDefault)
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.participant_kick_server), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelSpacerRow(
    spacer: ChannelSpacer,
    compactMode: Boolean,
    hasChildren: Boolean,
    isCollapsed: Boolean,
    participantCount: Int,
    isCurrent: Boolean,
    modifier: Modifier = Modifier,
    onToggleCollapse: () -> Unit,
    onDoubleClick: () -> Unit,
) {
    val starColors = LocalStarColors.current
    val clickableModifier = if (hasChildren) {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = onToggleCollapse,
                onDoubleClick = onDoubleClick,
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
