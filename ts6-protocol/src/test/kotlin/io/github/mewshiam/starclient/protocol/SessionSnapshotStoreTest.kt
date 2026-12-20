package io.github.mewshiam.starclient.protocol

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionSnapshotStoreTest {
    private val firstChannel = Ts3Channel(1, 0, 0, "Lobby", 0, false, true)
    private val secondChannel = Ts3Channel(2, 0, 1, "Games", 0, false, false)
    private val participant = Ts3Participant(7, 1, "Alice", false, false, false)

    @Test
    fun snapshotTracksMovesAndChannelCounts() {
        val store = SessionSnapshotStore()
        store.putChannel(firstChannel)
        store.putChannel(secondChannel)
        store.putParticipant(participant)

        assertEquals(listOf(1, 0), store.snapshot().channels.map { it.clientCount })

        store.updateParticipant(participant.id) { it.copy(channelId = secondChannel.id) }

        assertEquals(listOf(0, 1), store.snapshot().channels.map { it.clientCount })
    }

    @Test
    fun snapshotTracksEditsAndRemovals() {
        val store = SessionSnapshotStore()
        store.putChannel(firstChannel)
        store.putParticipant(participant)

        store.updateChannel(firstChannel.id) { it.copy(name = "Welcome") }
        store.removeParticipant(participant.id)

        val snapshot = store.snapshot()
        assertEquals("Welcome", snapshot.channels.single().name)
        assertEquals(0, snapshot.channels.single().clientCount)
        assertEquals(emptyList<Ts3Participant>(), snapshot.participants)
    }

    @Test
    fun snapshotDerivesOwnCurrentChannel() {
        val snapshot = SessionSnapshot(
            channels = listOf(firstChannel, secondChannel),
            participants = listOf(participant),
            ownClientId = participant.id,
        )

        assertEquals(firstChannel.id, snapshot.currentChannelId)
        assertEquals(null, snapshot.copy(ownClientId = 999).currentChannelId)
    }

    @Test
    fun snapshotTracksChannelSubscriptionsAndGroups() {
        val store = SessionSnapshotStore()
        store.putChannel(firstChannel)
        store.putChannel(secondChannel)
        store.putServerGroup(Ts3Group(id = 3, name = "Server Admin", sortId = 4))
        store.putChannelGroup(Ts3Group(id = 6, name = "Channel Admin", sortId = 1))
        store.putParticipant(participant.copy(databaseId = 42, serverGroupIds = listOf(5), channelGroupId = 8))

        store.setChannelSubscribed(secondChannel.id, true)
        store.addServerGroupToDatabaseClient(databaseId = 42, groupId = 3)
        val subscribedSnapshot = store.snapshot()
        assertEquals(setOf(secondChannel.id), subscribedSnapshot.subscribedChannelIds)
        assertEquals(true, subscribedSnapshot.channels.first { it.id == secondChannel.id }.isSubscribed)
        assertEquals("Server Admin", subscribedSnapshot.serverGroups[3]?.name)
        assertEquals("Channel Admin", subscribedSnapshot.channelGroups[6]?.name)
        assertEquals(listOf(5, 3), subscribedSnapshot.participants.single().serverGroupIds)

        store.setChannelSubscribed(secondChannel.id, false)
        store.removeServerGroupFromDatabaseClient(databaseId = 42, groupId = 5)
        store.setChannelGroupForDatabaseClient(channelId = firstChannel.id, databaseId = 42, channelGroupId = 6)
        val updated = store.snapshot()
        assertEquals(emptySet<Int>(), updated.subscribedChannelIds)
        assertEquals(false, updated.channels.first { it.id == secondChannel.id }.isSubscribed)
        assertEquals(listOf(3), updated.participants.single().serverGroupIds)
        assertEquals(6, updated.participants.single().channelGroupId)
    }

    @Test
    fun snapshotTracksServerNameAndResetsOnClear() {
        val store = SessionSnapshotStore()
        assertEquals("", store.snapshot().serverName)

        store.setServerName("  Star TeamSpeak  ")
        assertEquals("Star TeamSpeak", store.snapshot().serverName)

        store.setServerName("Updated Guild")
        assertEquals("Updated Guild", store.snapshot().serverName)

        store.clear()
        assertEquals("", store.snapshot().serverName)
    }
}
