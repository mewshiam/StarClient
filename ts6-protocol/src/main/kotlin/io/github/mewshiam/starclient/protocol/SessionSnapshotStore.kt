package io.github.mewshiam.starclient.protocol

internal class SessionSnapshotStore {
    private val lock = Any()
    private val channels = linkedMapOf<Int, Ts3Channel>()
    private val participants = linkedMapOf<Int, Ts3Participant>()
    private val streams = linkedMapOf<String, Ts6StreamInfo>()
    private val serverGroups = linkedMapOf<Int, Ts3Group>()
    private val channelGroups = linkedMapOf<Int, Ts3Group>()
    private val subscribedChannelIds = linkedSetOf<Int>()
    private var serverName: String = ""

    fun clear() = synchronized(lock) {
        channels.clear()
        participants.clear()
        streams.clear()
        serverGroups.clear()
        channelGroups.clear()
        subscribedChannelIds.clear()
        serverName = ""
    }

    fun setServerName(name: String) = synchronized(lock) {
        serverName = name.trim()
    }

    fun putChannel(channel: Ts3Channel) = synchronized(lock) {
        if (channel.isSubscribed) subscribedChannelIds.add(channel.id)
        channels[channel.id] = channel
    }

    fun updateChannel(id: Int, transform: (Ts3Channel) -> Ts3Channel) = synchronized(lock) {
        channels[id]?.let { channels[id] = transform(it) }
    }

    fun removeChannel(id: Int) = synchronized(lock) {
        channels.remove(id)
        subscribedChannelIds.remove(id)
    }

    fun setChannelSubscribed(id: Int, subscribed: Boolean) = synchronized(lock) {
        if (subscribed) {
            subscribedChannelIds.add(id)
        } else {
            subscribedChannelIds.remove(id)
        }
        channels[id]?.let { channels[id] = it.copy(isSubscribed = subscribed) }
    }

    fun putServerGroup(group: Ts3Group) = synchronized(lock) {
        serverGroups[group.id] = group
    }

    fun putChannelGroup(group: Ts3Group) = synchronized(lock) {
        channelGroups[group.id] = group
    }

    fun addServerGroupToDatabaseClient(databaseId: Int, groupId: Int) = synchronized(lock) {
        if (databaseId <= 0 || groupId <= 0) return@synchronized
        participants.entries
            .filter { it.value.databaseId == databaseId }
            .forEach { (id, participant) ->
                if (groupId !in participant.serverGroupIds) {
                    participants[id] = participant.copy(serverGroupIds = participant.serverGroupIds + groupId)
                }
            }
    }

    fun removeServerGroupFromDatabaseClient(databaseId: Int, groupId: Int) = synchronized(lock) {
        if (databaseId <= 0 || groupId <= 0) return@synchronized
        participants.entries
            .filter { it.value.databaseId == databaseId }
            .forEach { (id, participant) ->
                if (groupId in participant.serverGroupIds) {
                    participants[id] = participant.copy(
                        serverGroupIds = participant.serverGroupIds.filterNot { it == groupId },
                    )
                }
            }
    }

    fun setChannelGroupForDatabaseClient(channelId: Int, databaseId: Int, channelGroupId: Int) = synchronized(lock) {
        if (channelId <= 0 || databaseId <= 0 || channelGroupId <= 0) return@synchronized
        participants.entries
            .filter { it.value.databaseId == databaseId && it.value.channelId == channelId }
            .forEach { (id, participant) ->
                participants[id] = participant.copy(channelGroupId = channelGroupId)
            }
    }

    fun putParticipant(participant: Ts3Participant) = synchronized(lock) {
        participants[participant.id] = participant
    }

    fun updateParticipant(id: Int, transform: (Ts3Participant) -> Ts3Participant) = synchronized(lock) {
        participants[id]?.let { participants[id] = transform(it) }
    }

    fun removeParticipant(id: Int) = synchronized(lock) {
        participants.remove(id)
        streams.values.filter { it.clientId == id }.forEach { streams.remove(it.streamId) }
    }

    fun putStream(stream: Ts6StreamInfo) = synchronized(lock) {
        streams[stream.streamId] = stream
    }

    fun removeStream(streamId: String) = synchronized(lock) {
        streams.remove(streamId)
    }

    fun removeStreamsByClient(clientId: Int) = synchronized(lock) {
        streams.values.filter { it.clientId == clientId }.forEach { streams.remove(it.streamId) }
    }

    fun getStream(streamId: String): Ts6StreamInfo? = synchronized(lock) {
        streams[streamId]
    }

    fun snapshot(): SessionSnapshot = synchronized(lock) {
        val countsByChannel = participants.values.groupingBy { it.channelId }.eachCount()
        val streamsByClient = streams.values.groupBy { it.clientId }
        val subscribedCopy = subscribedChannelIds.toSet()
        SessionSnapshot(
            channels = channels.values.map { channel ->
                channel.copy(
                    clientCount = countsByChannel[channel.id] ?: 0,
                    isSubscribed = channel.isSubscribed || channel.id in subscribedCopy,
                )
            },
            participants = participants.values.map { participant ->
                val clientStreams = streamsByClient[participant.id].orEmpty()
                participant.copy(
                    hasActiveCamera = clientStreams.any { it.type == StreamType.CAMERA },
                    hasActiveScreen = clientStreams.any { it.type == StreamType.SCREEN || it.type == StreamType.WINDOW },
                    hasActiveStream = clientStreams.isNotEmpty(),
                )
            }.sortedBy { it.nickname.lowercase() },
            activeStreams = streams.values.toList(),
            serverGroups = serverGroups.toMap(),
            channelGroups = channelGroups.toMap(),
            subscribedChannelIds = subscribedCopy,
            serverName = serverName,
        )
    }
}
