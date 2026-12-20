package io.github.mewshiam.starclient.app.overlay

import io.github.mewshiam.starclient.app.service.MicrophoneMode
import io.github.mewshiam.starclient.audio.opus.AudioRouteKind
import io.github.mewshiam.starclient.protocol.ConnectionPhase
import io.github.mewshiam.starclient.protocol.SessionSnapshot
import io.github.mewshiam.starclient.protocol.Ts3Participant
import kotlin.math.hypot
import kotlin.math.roundToInt

data class OverlayParticipantItem(
    val participant: Ts3Participant,
    val isOwn: Boolean,
    val isSpeaking: Boolean,
)

data class OverlayRenderKey(
    val isExpanded: Boolean,
    val channelTitle: String,
    val pingMs: Int,
    val participants: List<OverlayParticipantItem>,
    val microphoneMode: MicrophoneMode,
    val playbackMuted: Boolean,
    val isSelfSpeaking: Boolean,
    val audioRouteId: Int,
    val audioRouteKind: AudioRouteKind,
    val audioRouteLabel: String,
    val showPttButton: Boolean,
    val alphaByte: Int,
)

internal fun buildOverlayRenderKey(
    isExpanded: Boolean,
    channelTitle: String,
    pingMs: Int,
    participants: List<OverlayParticipantItem>,
    microphoneMode: MicrophoneMode,
    playbackMuted: Boolean,
    isSelfSpeaking: Boolean,
    audioRouteId: Int,
    audioRouteKind: AudioRouteKind,
    audioRouteLabel: String,
    showPttButton: Boolean,
    alphaByte: Int,
): OverlayRenderKey = OverlayRenderKey(
    isExpanded = isExpanded,
    channelTitle = channelTitle,
    pingMs = pingMs,
    participants = participants,
    microphoneMode = microphoneMode,
    playbackMuted = playbackMuted,
    isSelfSpeaking = isSelfSpeaking,
    audioRouteId = audioRouteId,
    audioRouteKind = audioRouteKind,
    audioRouteLabel = audioRouteLabel,
    showPttButton = showPttButton,
    alphaByte = alphaByte,
)

internal fun shouldShowVoiceOverlay(
    phase: ConnectionPhase,
    overlayEnabled: Boolean,
    hasOverlayPermission: Boolean,
    onlyInBackground: Boolean,
    isAppInForeground: Boolean,
    isInPip: Boolean,
    hiddenForSession: Boolean,
): Boolean {
    if (phase != ConnectionPhase.CONNECTED) return false
    if (!overlayEnabled || !hasOverlayPermission) return false
    if (isInPip || hiddenForSession) return false
    if (onlyInBackground && isAppInForeground) return false
    return true
}

internal fun snapToHorizontalEdge(
    currentX: Int,
    viewWidthPx: Int,
    screenWidthPx: Int,
    edgeMarginPx: Int,
): Int {
    val maxX = (screenWidthPx - viewWidthPx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
    val centerX = currentX + viewWidthPx / 2
    return if (centerX < screenWidthPx / 2) edgeMarginPx else maxX
}

internal fun clampWindowPosition(
    x: Int,
    y: Int,
    viewWidthPx: Int,
    viewHeightPx: Int,
    screenWidthPx: Int,
    screenHeightPx: Int,
    minX: Int = 0,
    minY: Int = 0,
    bottomMarginPx: Int = 0,
): Pair<Int, Int> {
    val maxX = (screenWidthPx - viewWidthPx).coerceAtLeast(minX)
    val maxY = (screenHeightPx - viewHeightPx - bottomMarginPx).coerceAtLeast(minY)
    return x.coerceIn(minX, maxX) to y.coerceIn(minY, maxY)
}

internal fun isInDismissZone(
    bubbleCenterX: Float,
    bubbleCenterY: Float,
    targetCenterX: Float,
    targetCenterY: Float,
    hitRadiusPx: Float,
): Boolean = hypot(
    (bubbleCenterX - targetCenterX).toDouble(),
    (bubbleCenterY - targetCenterY).toDouble(),
) <= hitRadiusPx.toDouble()

internal fun selectOverlayParticipants(
    snapshot: SessionSnapshot,
    activeSpeakerIds: Set<Int>,
    isSelfSpeaking: Boolean,
    maxCount: Int = 12,
): List<OverlayParticipantItem> {
    val channelId = snapshot.currentChannelId ?: return emptyList()
    val ownId = snapshot.ownClientId
    return snapshot.participants
        .asSequence()
        .filter { it.channelId == channelId }
        .map { participant ->
            val isOwn = participant.id == ownId
            val isSpeaking = participant.isTalking ||
                (participant.id in activeSpeakerIds) ||
                (isOwn && isSelfSpeaking)
            OverlayParticipantItem(
                participant = participant,
                isOwn = isOwn,
                isSpeaking = isSpeaking,
            )
        }
        .sortedWith(
            compareByDescending<OverlayParticipantItem> { it.isSpeaking }
                .thenByDescending { it.isOwn }
                .thenBy { it.participant.nickname.lowercase() },
        )
        .take(maxCount)
        .toList()
}

internal fun formatOverlaySpeakerSummary(
    participants: List<OverlayParticipantItem>,
): String? {
    val speakers = participants.filter { it.isSpeaking }
    if (speakers.isEmpty()) return null
    val first = speakers.first().participant.nickname
    return if (speakers.size == 1) {
        first
    } else {
        "$first +${speakers.size - 1}"
    }
}

internal fun overlayAlphaByte(opacity: Float): Int =
    (opacity.coerceIn(0.45f, 1.0f) * 255f).roundToInt()
