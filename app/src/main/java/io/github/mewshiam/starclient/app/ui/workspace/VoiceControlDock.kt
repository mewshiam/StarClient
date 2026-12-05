package io.github.mewshiam.starclient.app.ui.workspace

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ScreenShare
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.HeadsetOff
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.mewshiam.starclient.app.R
import io.github.mewshiam.starclient.app.service.MicrophoneMode
import io.github.mewshiam.starclient.app.service.TeamSpeakServiceState
import io.github.mewshiam.starclient.app.ui.components.LtrText
import io.github.mewshiam.starclient.app.ui.components.labelRes
import io.github.mewshiam.starclient.app.ui.settings.labelRes
import io.github.mewshiam.starclient.app.ui.theme.LocalStarColors
import io.github.mewshiam.starclient.audio.opus.AudioRouteKind
import io.github.mewshiam.starclient.audio.opus.SuppressionMode
import kotlin.math.roundToInt

@Composable
fun VoiceControlDock(
    state: TeamSpeakServiceState,
    pttHapticsEnabled: Boolean,
    onMicrophoneModeChanged: (MicrophoneMode) -> Unit,
    onPushToTalkChanged: (Boolean) -> Unit,
    onVadThresholdChanged: (Float) -> Unit,
    onSuppressionModeChanged: (SuppressionMode) -> Unit,
    onPlaybackMutedChange: (Boolean) -> Unit,
    onAudioRouteSelected: (Int) -> Unit,
    onOpenCameraDialog: () -> Unit,
    onStopCamera: () -> Unit,
    onOpenScreenDialog: () -> Unit,
    onStopScreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val starColors = LocalStarColors.current
    val haptics = LocalHapticFeedback.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var routeMenuExpanded by remember { mutableStateOf(false) }
    var suppressionMenuExpanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(if (expanded) 180f else 0f, label = "dockChevron")

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = starColors.panel,
        border = BorderStroke(0.5.dp, starColors.borderSubtle),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Expandable DSP & Mic Mode Drawer
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        MicrophoneMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = state.microphoneMode == mode,
                                onClick = { onMicrophoneModeChanged(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = MicrophoneMode.entries.size,
                                ),
                            ) {
                                Text(
                                    text = stringResource(mode.labelRes()),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }

                    // Mic Input Level Meter + VAD Threshold
                    if (state.microphoneMode == MicrophoneMode.VOICE_ACTIVITY ||
                        state.microphoneMode == MicrophoneMode.CONTINUOUS ||
                        state.isTransmitting
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.mic_input_meter),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (state.microphoneMode == MicrophoneMode.VOICE_ACTIVITY) {
                                    LtrText(
                                        text = "${(state.vadThreshold * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(starColors.cardElevated),
                            ) {
                                val animatedLevel by animateFloatAsState(
                                    targetValue = state.micInputLevel.coerceIn(0f, 1f),
                                    label = "micMeter",
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedLevel)
                                        .fillMaxHeight()
                                        .background(
                                            if (state.isVadGateOpen) starColors.voiceActive else MaterialTheme.colorScheme.primary,
                                        ),
                                )
                            }
                            if (state.microphoneMode == MicrophoneMode.VOICE_ACTIVITY) {
                                Slider(
                                    value = state.vadThreshold,
                                    onValueChange = onVadThresholdChanged,
                                    valueRange = 0.05f..0.90f,
                                )
                            }
                        }
                    }

                    // Noise suppression dropdown row
                    Box {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { suppressionMenuExpanded = true },
                            shape = RoundedCornerShape(10.dp),
                            color = starColors.card,
                            border = BorderStroke(1.dp, starColors.borderSubtle),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.suppression_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = stringResource(state.suppressionMode.labelRes()),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = suppressionMenuExpanded,
                            onDismissRequest = { suppressionMenuExpanded = false },
                        ) {
                            SuppressionMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(mode.labelRes())) },
                                    onClick = {
                                        suppressionMenuExpanded = false
                                        onSuppressionModeChanged(mode)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            (state.microphoneError ?: state.audioRouting.error)?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Primary Dock Controls Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Primary Mic / PTT action pill
                val isLive = when (state.microphoneMode) {
                    MicrophoneMode.OFF -> false
                    MicrophoneMode.PUSH_TO_TALK -> state.isTransmitting
                    MicrophoneMode.VOICE_ACTIVITY -> state.isVadGateOpen
                    MicrophoneMode.CONTINUOUS -> state.isTransmitting
                }
                val micBgColor by animateColorAsState(
                    targetValue = when {
                        state.microphoneMode == MicrophoneMode.OFF -> starColors.cardElevated
                        isLive -> starColors.voiceActiveContainer
                        else -> MaterialTheme.colorScheme.primaryContainer
                    },
                    label = "micDockBg",
                )
                val micTint = when {
                    state.microphoneMode == MicrophoneMode.OFF -> starColors.mutedWarning
                    isLive -> starColors.voiceActive
                    else -> MaterialTheme.colorScheme.primary
                }

                if (state.microphoneMode == MicrophoneMode.PUSH_TO_TALK) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .pointerInput(pttHapticsEnabled) {
                                detectTapGestures(
                                    onPress = {
                                        if (pttHapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPushToTalkChanged(true)
                                        tryAwaitRelease()
                                        onPushToTalkChanged(false)
                                        if (pttHapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                )
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = micBgColor,
                        border = BorderStroke(1.dp, micTint.copy(alpha = 0.65f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = micTint, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(if (isLive) R.string.ptt_transmitting else R.string.ptt_hold_to_talk),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = micTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val next = if (state.microphoneMode == MicrophoneMode.OFF) {
                                    MicrophoneMode.VOICE_ACTIVITY
                                } else {
                                    MicrophoneMode.OFF
                                }
                                onMicrophoneModeChanged(next)
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = micBgColor,
                        border = BorderStroke(1.dp, micTint.copy(alpha = 0.6f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (state.microphoneMode == MicrophoneMode.OFF) Icons.Filled.MicOff else Icons.Filled.Mic,
                                contentDescription = null,
                                tint = micTint,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (state.microphoneMode == MicrophoneMode.VOICE_ACTIVITY && isLive) {
                                        R.string.vad_speaking
                                    } else {
                                        state.microphoneMode.labelRes()
                                    },
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = micTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Deafen toggle
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (state.playbackMuted) MaterialTheme.colorScheme.errorContainer else starColors.card,
                    border = BorderStroke(
                        1.dp,
                        if (state.playbackMuted) starColors.mutedWarning else starColors.borderSubtle,
                    ),
                ) {
                    IconButton(
                        onClick = { onPlaybackMutedChange(!state.playbackMuted) },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = if (state.playbackMuted) Icons.Filled.HeadsetOff else Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = stringResource(R.string.audio_deafen),
                            tint = if (state.playbackMuted) starColors.mutedWarning else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // Audio Route Picker
                Box {
                    val activeRoute = state.audioRouting.selectedRoute
                    val routeIcon = when (activeRoute.kind) {
                        AudioRouteKind.BLUETOOTH -> Icons.Filled.BluetoothAudio
                        AudioRouteKind.WIRED -> Icons.Filled.Headset
                        AudioRouteKind.USB -> Icons.Filled.Usb
                        AudioRouteKind.EARPIECE -> Icons.Filled.PhoneInTalk
                        AudioRouteKind.SPEAKER,
                        AudioRouteKind.SYSTEM,
                        AudioRouteKind.OTHER,
                        -> Icons.AutoMirrored.Outlined.VolumeUp
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = starColors.card,
                        border = BorderStroke(1.dp, starColors.borderSubtle),
                    ) {
                        IconButton(
                            onClick = { routeMenuExpanded = true },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = routeIcon,
                                contentDescription = stringResource(R.string.audio_route_label),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = routeMenuExpanded,
                        onDismissRequest = { routeMenuExpanded = false },
                    ) {
                        state.audioRouting.routes.forEach { route ->
                            val isSelected = route.id == state.audioRouting.selectedRouteId
                            val labelText = when (route.kind) {
                                AudioRouteKind.SYSTEM -> stringResource(R.string.audio_route_system)
                                AudioRouteKind.SPEAKER -> stringResource(R.string.audio_route_speaker)
                                AudioRouteKind.EARPIECE -> stringResource(R.string.audio_route_earpiece)
                                AudioRouteKind.BLUETOOTH -> route.label.ifBlank { stringResource(R.string.audio_route_bluetooth) }
                                AudioRouteKind.WIRED -> route.label.ifBlank { stringResource(R.string.audio_route_wired) }
                                AudioRouteKind.USB -> route.label.ifBlank { stringResource(R.string.audio_route_usb) }
                                AudioRouteKind.OTHER -> route.label.ifBlank { stringResource(R.string.audio_route_label) }
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = labelText,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                onClick = {
                                    routeMenuExpanded = false
                                    onAudioRouteSelected(route.id)
                                },
                            )
                        }
                    }
                }

                // Quick Camera & Screen toggles
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (state.isBroadcastingCamera) MaterialTheme.colorScheme.primaryContainer else starColors.card,
                    border = BorderStroke(
                        1.dp,
                        if (state.isBroadcastingCamera) MaterialTheme.colorScheme.primary else starColors.borderSubtle,
                    ),
                ) {
                    IconButton(
                        onClick = {
                            if (state.isBroadcastingCamera) onStopCamera() else onOpenCameraDialog()
                        },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = stringResource(R.string.streams_broadcast_camera),
                            tint = if (state.isBroadcastingCamera) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (state.isBroadcastingScreen) MaterialTheme.colorScheme.primaryContainer else starColors.card,
                    border = BorderStroke(
                        1.dp,
                        if (state.isBroadcastingScreen) MaterialTheme.colorScheme.primary else starColors.borderSubtle,
                    ),
                ) {
                    IconButton(
                        onClick = {
                            if (state.isBroadcastingScreen) onStopScreen() else onOpenScreenDialog()
                        },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ScreenShare,
                            contentDescription = stringResource(R.string.streams_broadcast_screen),
                            tint = if (state.isBroadcastingScreen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // Expand DSP drawer button
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (expanded) MaterialTheme.colorScheme.primaryContainer else starColors.card,
                    border = BorderStroke(1.dp, starColors.borderSubtle),
                ) {
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Outlined.Tune,
                            contentDescription = stringResource(R.string.audio_dock_header),
                            modifier = Modifier.rotate(if (expanded) 180f else chevronRotation),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
