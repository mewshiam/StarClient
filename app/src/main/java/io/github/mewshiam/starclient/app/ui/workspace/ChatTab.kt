package io.github.mewshiam.starclient.app.ui.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.mewshiam.starclient.app.R
import io.github.mewshiam.starclient.app.service.TeamSpeakServiceState
import io.github.mewshiam.starclient.app.ui.components.LtrText
import io.github.mewshiam.starclient.app.ui.theme.LocalStarColors
import io.github.mewshiam.starclient.protocol.ChatMessage
import io.github.mewshiam.starclient.protocol.ChatTarget
import java.text.DateFormat
import java.util.Date

@Composable
fun ChatTab(
    state: TeamSpeakServiceState,
    selectedTarget: ChatTarget,
    selectedDirectPeerId: Int?,
    onSelectTarget: (ChatTarget) -> Unit,
    onSelectDirectPeer: (Int) -> Unit,
    onSendMessage: (ChatTarget, Int, String) -> Unit,
    onMarkRead: (ChatTarget, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val starColors = LocalStarColors.current
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val directPeers = remember(state.chatMessages, state.snapshot.participants, selectedDirectPeerId) {
        val idsFromMessages = state.chatMessages
            .filter { it.target == ChatTarget.PRIVATE }
            .map { if (it.isOwn) it.targetId else it.senderId }
            .filter { it > 0 }
        val combinedIds = (idsFromMessages + listOfNotNull(selectedDirectPeerId)).distinct()
        combinedIds.map { id ->
            val nick = state.snapshot.participants.firstOrNull { it.id == id }?.nickname
                ?: state.chatMessages.lastOrNull { it.senderId == id && !it.isOwn }?.senderName
                ?: "Client #$id"
            id to nick
        }
    }

    val activePeerId = selectedDirectPeerId ?: directPeers.firstOrNull()?.first

    LaunchedEffect(selectedTarget, activePeerId, state.chatMessages.size) {
        when (selectedTarget) {
            ChatTarget.SERVER -> onMarkRead(ChatTarget.SERVER, 0)
            ChatTarget.CHANNEL -> onMarkRead(ChatTarget.CHANNEL, 0)
            ChatTarget.PRIVATE -> activePeerId?.let { onMarkRead(ChatTarget.PRIVATE, it) }
        }
    }

    val filteredMessages = remember(state.chatMessages, selectedTarget, activePeerId) {
        when (selectedTarget) {
            ChatTarget.SERVER -> state.chatMessages.filter { it.target == ChatTarget.SERVER }
            ChatTarget.CHANNEL -> state.chatMessages.filter { it.target == ChatTarget.CHANNEL }
            ChatTarget.PRIVATE -> state.chatMessages.filter {
                it.target == ChatTarget.PRIVATE &&
                    (activePeerId == null || it.senderId == activePeerId || it.targetId == activePeerId)
            }
        }
    }

    LaunchedEffect(filteredMessages.size) {
        if (filteredMessages.isNotEmpty()) {
            listState.animateScrollToItem(filteredMessages.lastIndex)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Target switcher pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChatTargetChip(
                label = stringResource(R.string.chat_target_channel),
                selected = selectedTarget == ChatTarget.CHANNEL,
                unreadCount = state.unreadChannelChat,
                onClick = { onSelectTarget(ChatTarget.CHANNEL) },
            )
            ChatTargetChip(
                label = stringResource(R.string.chat_target_server),
                selected = selectedTarget == ChatTarget.SERVER,
                unreadCount = state.unreadServerChat,
                onClick = { onSelectTarget(ChatTarget.SERVER) },
            )
            ChatTargetChip(
                label = stringResource(R.string.chat_target_direct),
                selected = selectedTarget == ChatTarget.PRIVATE,
                unreadCount = state.unreadPrivatePeers.values.sum(),
                onClick = { onSelectTarget(ChatTarget.PRIVATE) },
            )
        }

        if (selectedTarget == ChatTarget.PRIVATE && directPeers.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                directPeers.forEach { (peerId, peerNick) ->
                    val unread = state.unreadPrivatePeers[peerId] ?: 0
                    FilterChip(
                        selected = peerId == activePeerId,
                        onClick = { onSelectDirectPeer(peerId) },
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(peerNick)
                                if (unread > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }

        if (filteredMessages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.chat_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (selectedTarget == ChatTarget.PRIVATE && activePeerId == null) {
                            stringResource(R.string.chat_select_peer_hint)
                        } else {
                            stringResource(R.string.chat_empty_subtitle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filteredMessages, key = { it.id }) { msg ->
                    ChatMessageRow(message = msg)
                }
            }
        }

        // Composer
        val canSend = draft.isNotBlank() &&
            (selectedTarget != ChatTarget.PRIVATE || activePeerId != null)
        Surface(
            color = starColors.panel,
            border = BorderStroke(0.5.dp, starColors.borderSubtle),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f),
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    placeholder = { Text(stringResource(R.string.chat_composer_hint)) },
                )
                FilledIconButton(
                    onClick = {
                        val targetId = when (selectedTarget) {
                            ChatTarget.SERVER -> 0
                            ChatTarget.CHANNEL -> state.snapshot.currentChannelId ?: 0
                            ChatTarget.PRIVATE -> activePeerId ?: 0
                        }
                        onSendMessage(selectedTarget, targetId, draft)
                        draft = ""
                    },
                    enabled = canSend,
                    modifier = Modifier.size(46.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.chat_send),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatTargetChip(
    label: String,
    selected: Boolean,
    unreadCount: Int,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                if (unreadCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        LtrText(
                            text = unreadCount.coerceAtMost(99).toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun ChatMessageRow(message: ChatMessage) {
    val starColors = LocalStarColors.current
    val timeText = remember(message.timestampMs) {
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(message.timestampMs))
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (message.isOwn) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            starColors.card
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (message.isOwn) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                starColors.borderSubtle
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = message.senderName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (message.isOwn) MaterialTheme.colorScheme.primary else starColors.voiceActive,
                )
                LtrText(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = message.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
