package io.github.mewshiam.starclient.app.ui.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StopScreenShare
import androidx.compose.material.icons.automirrored.outlined.ScreenShare
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mewshiam.starclient.app.R
import io.github.mewshiam.starclient.app.service.StreamViewer
import io.github.mewshiam.starclient.app.service.TeamSpeakServiceState
import io.github.mewshiam.starclient.app.service.WatchedStream
import io.github.mewshiam.starclient.app.ui.components.LtrText
import io.github.mewshiam.starclient.app.ui.components.labelRes
import io.github.mewshiam.starclient.app.ui.components.localizedTitle
import io.github.mewshiam.starclient.app.ui.theme.LocalStarColors
import io.github.mewshiam.starclient.app.video.WebRtcManager
import io.github.mewshiam.starclient.app.video.WebRtcVideoView
import org.webrtc.RendererCommon

@Composable
fun StreamsTab(
    state: TeamSpeakServiceState,
    webRtcManager: WebRtcManager?,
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
    modifier: Modifier = Modifier,
) {
    val starColors = LocalStarColors.current
    val remoteVideoTracks = webRtcManager?.remoteVideoTracks?.collectAsStateWithLifecycle()?.value.orEmpty()
    val localVideoTrack = webRtcManager?.localVideoTrack?.collectAsStateWithLifecycle()?.value

    val availableRemoteStreams = state.snapshot.activeStreams.filter { info ->
        info.clientId != state.snapshot.ownClientId &&
            state.watchingStreams.none { it.streamId == info.streamId }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Broadcast controls row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        if (state.isBroadcastingCamera) onStopCamera() else onOpenCameraDialog()
                    },
                    modifier = Modifier.weight(1f),
                    colors = if (state.isBroadcastingCamera) {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    } else ButtonDefaults.filledTonalButtonColors(),
                ) {
                    Icon(
                        imageVector = if (state.isBroadcastingCamera) Icons.Filled.VideocamOff else Icons.Filled.Videocam,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(
                            if (state.isBroadcastingCamera) R.string.streams_stop_camera else R.string.streams_broadcast_camera,
                        ),
                    )
                }

                FilledTonalButton(
                    onClick = {
                        if (state.isBroadcastingScreen) onStopScreen() else onOpenScreenDialog()
                    },
                    modifier = Modifier.weight(1f),
                    colors = if (state.isBroadcastingScreen) {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    } else ButtonDefaults.filledTonalButtonColors(),
                ) {
                    Icon(
                        imageVector = if (state.isBroadcastingScreen) {
                            Icons.AutoMirrored.Filled.StopScreenShare
                        } else {
                            Icons.AutoMirrored.Outlined.ScreenShare
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(
                            if (state.isBroadcastingScreen) R.string.streams_stop_screen else R.string.streams_broadcast_screen,
                        ),
                    )
                }
            }
        }

        // Local broadcast preview card
        if ((state.isBroadcastingCamera || state.isBroadcastingScreen) && webRtcManager != null) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = starColors.card),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (state.isBroadcastingCamera && localVideoTrack != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                                    .background(Color.Black),
                            ) {
                                WebRtcVideoView(
                                    videoTrack = localVideoTrack,
                                    eglBaseContext = webRtcManager.eglBase.eglBaseContext,
                                    mirror = state.isFrontCamera,
                                    scalingType = RendererCommon.ScalingType.SCALE_ASPECT_FIT,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                IconButton(
                                    onClick = onSwitchCamera,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50)),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Cameraswitch,
                                        contentDescription = stringResource(R.string.streams_switch_camera),
                                        tint = Color.White,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(
                                        if (state.isBroadcastingScreen) R.string.streams_broadcast_screen else R.string.streams_broadcast_camera,
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LtrText(
                                        text = state.currentStreamPreset.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = stringResource(R.string.streams_viewer_count, state.activeViewers.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (state.isSharingSystemAudio) {
                                        Text(
                                            text = stringResource(R.string.streams_internal_audio_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = starColors.voiceActive,
                                        )
                                    }
                                }
                            }
                            Switch(
                                checked = state.autoAcceptStreamViewers,
                                onCheckedChange = { onToggleAutoAcceptViewers() },
                            )
                        }
                    }
                }
            }
        }

        // Pending viewer requests
        if (state.pendingViewerRequests.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = starColors.card),
                    border = BorderStroke(1.dp, starColors.awayStatus.copy(alpha = 0.6f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.streams_pending_requests),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        state.pendingViewerRequests.forEach { viewer ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(viewer.nickname, style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { onRejectViewer(viewer) }) {
                                        Text(stringResource(R.string.streams_reject), color = MaterialTheme.colorScheme.error)
                                    }
                                    Button(onClick = { onAcceptViewer(viewer) }) {
                                        Text(stringResource(R.string.streams_accept))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Available streams in channel
        if (availableRemoteStreams.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.streams_available_header),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            items(availableRemoteStreams, key = { "avail_${it.streamId}" }) { streamInfo ->
                val owner = state.snapshot.participants.firstOrNull { it.id == streamInfo.clientId }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = starColors.card),
                    border = BorderStroke(1.dp, starColors.borderSubtle),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = if (streamInfo.isScreenOrWindow) {
                                    Icons.AutoMirrored.Outlined.ScreenShare
                                } else {
                                    Icons.Filled.Videocam
                                },
                                contentDescription = null,
                                tint = starColors.liveBadge,
                            )
                            Column {
                                Text(
                                    text = owner?.nickname ?: stringResource(R.string.service_client_fallback, streamInfo.clientId),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = streamInfo.localizedTitle(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Button(onClick = { onWatchStream(streamInfo.clientId, streamInfo.streamId) }) {
                            Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.streams_watch))
                        }
                    }
                }
            }
        }

        // Watched remote streams
        if (state.watchingStreams.isNotEmpty() && webRtcManager != null) {
            item {
                Text(
                    text = stringResource(R.string.streams_watching_header),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            items(state.watchingStreams, key = { "watch_${it.streamId}" }) { watched ->
                WatchedStreamCard(
                    stream = watched,
                    videoTrack = remoteVideoTracks[watched.streamId],
                    webRtcManager = webRtcManager,
                    onFullscreen = { onOpenFullscreen(watched.streamId) },
                    onStopWatching = { onStopWatchingStream(watched.streamId) },
                )
            }
        }

        // Empty state
        if (!state.isBroadcastingCamera &&
            !state.isBroadcastingScreen &&
            availableRemoteStreams.isEmpty() &&
            state.watchingStreams.isEmpty()
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = starColors.card.copy(alpha = 0.6f)),
                    border = BorderStroke(1.dp, starColors.borderSubtle),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = stringResource(R.string.streams_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.streams_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchedStreamCard(
    stream: WatchedStream,
    videoTrack: org.webrtc.VideoTrack?,
    webRtcManager: WebRtcManager,
    onFullscreen: () -> Unit,
    onStopWatching: () -> Unit,
) {
    val starColors = LocalStarColors.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = starColors.card),
        border = BorderStroke(1.dp, starColors.borderSubtle),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                if (videoTrack != null) {
                    WebRtcVideoView(
                        videoTrack = videoTrack,
                        eglBaseContext = webRtcManager.eglBase.eglBaseContext,
                        scalingType = RendererCommon.ScalingType.SCALE_ASPECT_FIT,
                        onTap = onFullscreen,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    CircularProgressIndicator(color = Color.White)
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = onFullscreen,
                        modifier = Modifier
                            .size(34.dp)
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50)),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = stringResource(R.string.streams_fullscreen),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onStopWatching,
                        modifier = Modifier
                            .size(34.dp)
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50)),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.streams_stop_watching),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stream.nickname.ifBlank { stringResource(R.string.stream_video_fallback) },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stream.name.ifBlank { stringResource(stream.type.labelRes()) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(onClick = onFullscreen) {
                    Text(stringResource(R.string.streams_fullscreen))
                }
            }
        }
    }
}
