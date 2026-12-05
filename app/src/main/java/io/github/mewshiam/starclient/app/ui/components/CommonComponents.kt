package io.github.mewshiam.starclient.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.mewshiam.starclient.app.R
import io.github.mewshiam.starclient.app.ui.theme.LocalStarColors
import io.github.mewshiam.starclient.audio.opus.SuppressionMode
import io.github.mewshiam.starclient.protocol.ConnectionPhase
import io.github.mewshiam.starclient.protocol.StreamPreset
import io.github.mewshiam.starclient.protocol.StreamType
import io.github.mewshiam.starclient.protocol.Ts6StreamInfo

@Composable
fun StarClientBrandBadge(
    modifier: Modifier = Modifier,
    iconSize: Dp = 32.dp,
    showTagline: Boolean = false,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_starclient_mark),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.size(iconSize),
        )
        androidx.compose.foundation.layout.Column {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (showTagline) {
                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun LtrText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = text,
            modifier = modifier,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow,
        )
    }
}

@Composable
fun ConnectionPhasePill(
    phase: ConnectionPhase,
    pingMs: Int = -1,
    modifier: Modifier = Modifier,
) {
    val starColors = LocalStarColors.current
    val (labelRes, dotColor, containerColor) = when (phase) {
        ConnectionPhase.CONNECTED -> Triple(
            R.string.status_connected,
            starColors.voiceActive,
            starColors.voiceActiveContainer,
        )
        ConnectionPhase.CONNECTING -> Triple(
            R.string.status_connecting,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer,
        )
        ConnectionPhase.RECONNECTING -> Triple(
            R.string.status_reconnecting,
            starColors.awayStatus,
            starColors.awayStatus.copy(alpha = 0.16f),
        )
        ConnectionPhase.DISCONNECTING -> Triple(
            R.string.status_disconnecting,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceVariant,
        )
        ConnectionPhase.ERROR -> Triple(
            R.string.status_error,
            starColors.mutedWarning,
            MaterialTheme.colorScheme.errorContainer,
        )
        ConnectionPhase.DISCONNECTED -> Triple(
            R.string.status_disconnected,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceVariant,
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            if (phase == ConnectionPhase.CONNECTED && pingMs >= 0) {
                val pingColor = when {
                    pingMs <= 80 -> starColors.pingGood
                    pingMs <= 160 -> starColors.pingFair
                    else -> starColors.pingPoor
                }
                Icon(
                    imageVector = Icons.Filled.NetworkPing,
                    contentDescription = null,
                    tint = pingColor,
                    modifier = Modifier.size(13.dp),
                )
                LtrText(
                    text = stringResource(R.string.ping_ms, pingMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = pingColor,
                    fontWeight = FontWeight.SemiBold,
                )
            } else {
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun ParticipantAvatar(
    nickname: String,
    isTalking: Boolean,
    isAway: Boolean,
    isMuted: Boolean,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    val starColors = LocalStarColors.current
    val ringColor by animateColorAsState(
        targetValue = when {
            isTalking -> starColors.voiceActive
            isAway -> starColors.awayStatus
            isMuted -> starColors.mutedWarning.copy(alpha = 0.65f)
            else -> starColors.borderSubtle
        },
        label = "avatarRingColor",
    )
    val ringWidth by animateDpAsState(
        targetValue = if (isTalking) 2.5.dp else 1.dp,
        label = "avatarRingWidth",
    )
    val initial = nickname.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    if (isTalking) starColors.voiceActiveContainer else starColors.cardElevated,
                )
                .border(ringWidth, ringColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isTalking) starColors.voiceActive else MaterialTheme.colorScheme.onSurface,
            )
        }
        if (isAway) {
            Icon(
                imageVector = Icons.Outlined.PauseCircle,
                contentDescription = null,
                tint = starColors.awayStatus,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(starColors.panel),
            )
        }
    }
}

@StringRes
fun StreamPreset.descriptionRes(): Int = when (this) {
    StreamPreset.BALANCED_720P_30 -> R.string.stream_preset_balanced
    StreamPreset.HIGH_1080P_30 -> R.string.stream_preset_high
    StreamPreset.GAMING_720P_60 -> R.string.stream_preset_gaming
    StreamPreset.LOW_480P_30 -> R.string.stream_preset_low
}

@StringRes
fun StreamType.labelRes(): Int = when (this) {
    StreamType.SCREEN -> R.string.stream_type_screen
    StreamType.WINDOW -> R.string.stream_type_window
    StreamType.CAMERA -> R.string.stream_type_camera
    StreamType.UNKNOWN -> R.string.stream_type_generic
}

@Composable
fun Ts6StreamInfo.localizedTitle(): String {
    if (description.isNotBlank()) return description
    return stringResource(type.labelRes())
}

@StringRes
fun SuppressionMode.labelRes(): Int = when (this) {
    SuppressionMode.STAR_CLARITY -> R.string.suppression_star_clarity
    SuppressionMode.DEEPFILTER -> R.string.suppression_deepfilter
    SuppressionMode.RNNOISE -> R.string.suppression_rnnoise
    SuppressionMode.NOISE_SUPPRESSOR -> R.string.suppression_android
    SuppressionMode.BOTH -> R.string.suppression_both
    SuppressionMode.OFF -> R.string.suppression_off
}
