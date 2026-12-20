package io.github.mewshiam.starclient.app.ui.workspace

import io.github.mewshiam.starclient.protocol.SessionSnapshot
import io.github.mewshiam.starclient.protocol.Ts3Channel
import io.github.mewshiam.starclient.protocol.Ts3Participant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelSwitchPolicyTest {
    private val lobby = Ts3Channel(1, 0, 0, "Lobby", 0, false, true)
    private val game = Ts3Channel(2, 0, 1, "Game", 0, false, false)

    private fun participant(id: Int, channelId: Int, name: String) = Ts3Participant(
        id = id,
        channelId = channelId,
        nickname = name,
        isTalking = false,
        isInputMuted = false,
        isOutputMuted = false,
    )

    @Test
    fun confirmsOnlyWhenEnabledOccupiedAndSwitchingToAnotherChannel() {
        val alone = SessionSnapshot(
            channels = listOf(lobby, game),
            participants = listOf(
                participant(1, 1, "Me"),
                participant(2, 2, "OtherRoom"),
            ),
            ownClientId = 1,
        )
        assertEquals(emptyList<Ts3Participant>(), otherParticipantsInCurrentChannel(alone))
        assertFalse(shouldConfirmChannelSwitch(confirmEnabled = true, snapshot = alone, targetChannelId = 2))

        val oneOther = alone.copy(
            participants = listOf(
                participant(1, 1, "Me"),
                participant(2, 1, "Alice"),
            ),
        )
        assertEquals(listOf("Alice"), otherParticipantsInCurrentChannel(oneOther).map { it.nickname })
        assertTrue(shouldConfirmChannelSwitch(confirmEnabled = true, snapshot = oneOther, targetChannelId = 2))
        assertFalse(shouldConfirmChannelSwitch(confirmEnabled = false, snapshot = oneOther, targetChannelId = 2))
        assertFalse(shouldConfirmChannelSwitch(confirmEnabled = true, snapshot = oneOther, targetChannelId = 1))

        val multipleOthers = oneOther.copy(
            participants = listOf(
                participant(1, 1, "Me"),
                participant(2, 1, "Alice"),
                participant(3, 1, "Bob"),
            ),
        )
        assertEquals(2, otherParticipantsInCurrentChannel(multipleOthers).size)
        assertTrue(shouldConfirmChannelSwitch(confirmEnabled = true, snapshot = multipleOthers, targetChannelId = 2))

        val notInChannel = multipleOthers.copy(ownClientId = 999)
        assertFalse(shouldConfirmChannelSwitch(confirmEnabled = true, snapshot = notInChannel, targetChannelId = 2))
    }
}
