package io.github.mewshiam.starclient.app.overlay

import io.github.mewshiam.starclient.app.service.MicrophoneMode
import io.github.mewshiam.starclient.audio.opus.AudioRouteKind
import io.github.mewshiam.starclient.protocol.ConnectionPhase
import io.github.mewshiam.starclient.protocol.SessionSnapshot
import io.github.mewshiam.starclient.protocol.Ts3Channel
import io.github.mewshiam.starclient.protocol.Ts3Participant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayPolicyTest {
    @Test
    fun visibilityRespectsConnectionPermissionPipAndForegroundOption() {
        assertFalse(
            shouldShowVoiceOverlay(
                phase = ConnectionPhase.CONNECTING,
                overlayEnabled = true,
                hasOverlayPermission = true,
                onlyInBackground = false,
                isAppInForeground = true,
                isInPip = false,
                hiddenForSession = false,
            ),
        )
        assertFalse(
            shouldShowVoiceOverlay(
                phase = ConnectionPhase.CONNECTED,
                overlayEnabled = true,
                hasOverlayPermission = false,
                onlyInBackground = false,
                isAppInForeground = false,
                isInPip = false,
                hiddenForSession = false,
            ),
        )
        assertFalse(
            shouldShowVoiceOverlay(
                phase = ConnectionPhase.CONNECTED,
                overlayEnabled = true,
                hasOverlayPermission = true,
                onlyInBackground = true,
                isAppInForeground = true,
                isInPip = false,
                hiddenForSession = false,
            ),
        )
        assertTrue(
            shouldShowVoiceOverlay(
                phase = ConnectionPhase.CONNECTED,
                overlayEnabled = true,
                hasOverlayPermission = true,
                onlyInBackground = false,
                isAppInForeground = true,
                isInPip = false,
                hiddenForSession = false,
            ),
        )
        assertFalse(
            shouldShowVoiceOverlay(
                phase = ConnectionPhase.CONNECTED,
                overlayEnabled = true,
                hasOverlayPermission = true,
                onlyInBackground = false,
                isAppInForeground = false,
                isInPip = true,
                hiddenForSession = false,
            ),
        )
        assertFalse(
            shouldShowVoiceOverlay(
                phase = ConnectionPhase.CONNECTED,
                overlayEnabled = true,
                hasOverlayPermission = true,
                onlyInBackground = true,
                isAppInForeground = false,
                isInPip = false,
                hiddenForSession = true,
            ),
        )
    }

    @Test
    fun snapClampAndDismissGeometryBehaveAccurately() {
        assertEquals(20, snapToHorizontalEdge(currentX = 200, viewWidthPx = 100, screenWidthPx = 1080, edgeMarginPx = 20))
        assertEquals(960, snapToHorizontalEdge(currentX = 600, viewWidthPx = 100, screenWidthPx = 1080, edgeMarginPx = 20))

        val (cx, cy) = clampWindowPosition(
            x = -50,
            y = 2500,
            viewWidthPx = 300,
            viewHeightPx = 400,
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            minX = 10,
            minY = 40,
            bottomMarginPx = 40,
        )
        assertEquals(10, cx)
        assertEquals(1960, cy)

        assertTrue(isInDismissZone(540f, 2200f, 540f, 2240f, 120f))
        assertFalse(isInDismissZone(200f, 1500f, 540f, 2240f, 120f))
    }

    @Test
    fun participantsPrioritizeSpeakingUsersWithinCurrentChannel() {
        val snapshot = SessionSnapshot(
            channels = listOf(
                Ts3Channel(1, 0, 0, "Lobby", 3, false, true),
                Ts3Channel(2, 0, 1, "Other", 1, false, false),
            ),
            participants = listOf(
                Ts3Participant(1, 1, "Me", false, false, false),
                Ts3Participant(2, 1, "Zed", false, false, false),
                Ts3Participant(3, 1, "Amy", false, false, false),
                Ts3Participant(4, 2, "Outsider", true, false, false),
            ),
            ownClientId = 1,
        )

        val items = selectOverlayParticipants(
            snapshot = snapshot,
            activeSpeakerIds = setOf(2),
            isSelfSpeaking = false,
        )
        assertEquals(listOf("Zed", "Me", "Amy"), items.map { it.participant.nickname })
        assertEquals("Zed", formatOverlaySpeakerSummary(items))

        val multi = selectOverlayParticipants(
            snapshot = snapshot,
            activeSpeakerIds = setOf(2, 3),
            isSelfSpeaking = true,
        )
        assertEquals("Me +2", formatOverlaySpeakerSummary(multi))

        val silent = selectOverlayParticipants(
            snapshot = snapshot,
            activeSpeakerIds = emptySet(),
            isSelfSpeaking = false,
        )
        assertNull(formatOverlaySpeakerSummary(silent))
    }

    @Test
    fun renderKeyIgnoresUnrelatedFieldsAndChangesOnVisibleState() {
        val participants = listOf(
            OverlayParticipantItem(
                participant = Ts3Participant(1, 1, "Me", false, false, false),
                isOwn = true,
                isSpeaking = false,
            ),
        )
        val base = buildOverlayRenderKey(
            isExpanded = false,
            channelTitle = "Lobby",
            pingMs = 35,
            participants = participants,
            microphoneMode = MicrophoneMode.PUSH_TO_TALK,
            playbackMuted = false,
            isSelfSpeaking = false,
            audioRouteId = 0,
            audioRouteKind = AudioRouteKind.SYSTEM,
            audioRouteLabel = "System",
            showPttButton = true,
            alphaByte = 235,
        )
        val identical = buildOverlayRenderKey(
            isExpanded = false,
            channelTitle = "Lobby",
            pingMs = 35,
            participants = participants,
            microphoneMode = MicrophoneMode.PUSH_TO_TALK,
            playbackMuted = false,
            isSelfSpeaking = false,
            audioRouteId = 0,
            audioRouteKind = AudioRouteKind.SYSTEM,
            audioRouteLabel = "System",
            showPttButton = true,
            alphaByte = 235,
        )
        assertEquals(base, identical)
        assertNotEquals(base, base.copy(isExpanded = true))
        assertNotEquals(base, base.copy(channelTitle = "Game"))
        assertNotEquals(base, base.copy(isSelfSpeaking = true))
        assertNotEquals(base, base.copy(microphoneMode = MicrophoneMode.OFF))
        assertNotEquals(base, base.copy(audioRouteKind = AudioRouteKind.SPEAKER))
    }
}
