package io.github.mewshiam.starclient.app.service

import io.github.mewshiam.starclient.protocol.SessionSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamSpeakServiceStateTest {
    @Test
    fun calculatesTotalUnreadAcrossTargets() {
        val state = TeamSpeakServiceState(
            unreadServerChat = 2,
            unreadChannelChat = 3,
            unreadPrivatePeers = mapOf(10 to 1, 20 to 4),
        )
        assertEquals(10, state.totalUnreadChat)
    }

    @Test
    fun speakerTrackerTracksEdgesStopFramesAndExpiry() {
        var now = 1_000L
        val tracker = SpeakerActivityTracker(holdMs = 400L) { now }

        assertEquals(setOf(7), tracker.recordFrame(7, hasAudio = true))
        now = 1_100L
        assertNull(tracker.recordFrame(7, hasAudio = true))
        assertEquals(setOf(7, 9), tracker.recordFrame(9, hasAudio = true))

        // Explicit empty stop packet clears immediately.
        assertEquals(setOf(7), tracker.recordFrame(9, hasAudio = false))
        assertNull(tracker.recordFrame(9, hasAudio = false))

        // Remaining speaker expires after holdMs of silence.
        now = 1_450L
        assertNull(tracker.expire())
        now = 1_500L
        assertEquals(emptySet<Int>(), tracker.expire())
        assertTrue(tracker.isEmpty())
    }

    @Test
    fun selfSpeakingReflectsActiveTransmitState() {
        assertFalse(TeamSpeakServiceState(microphoneMode = MicrophoneMode.OFF, isTransmitting = true).isSelfSpeaking)
        assertTrue(TeamSpeakServiceState(microphoneMode = MicrophoneMode.PUSH_TO_TALK, isTransmitting = true).isSelfSpeaking)
        assertTrue(TeamSpeakServiceState(microphoneMode = MicrophoneMode.VOICE_ACTIVITY, isVadGateOpen = true).isSelfSpeaking)
        assertFalse(TeamSpeakServiceState(microphoneMode = MicrophoneMode.VOICE_ACTIVITY, isVadGateOpen = false, isTransmitting = true).isSelfSpeaking)
    }

    @Test
    fun displayServerNamePrefersRealServerNameThenFallbackLabel() {
        assertEquals(
            "Sun Voice Server",
            TeamSpeakServiceState(
                serverLabel = "tssv.ir",
                snapshot = SessionSnapshot(serverName = "Sun Voice Server"),
            ).displayServerName,
        )
        assertEquals(
            "tssv.ir",
            TeamSpeakServiceState(
                serverLabel = "tssv.ir",
                snapshot = SessionSnapshot(serverName = "   "),
            ).displayServerName,
        )
        assertEquals("", TeamSpeakServiceState().displayServerName)
    }
}
