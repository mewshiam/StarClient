package io.github.mewshiam.starclient.app.service

import org.junit.Assert.assertEquals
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
}
