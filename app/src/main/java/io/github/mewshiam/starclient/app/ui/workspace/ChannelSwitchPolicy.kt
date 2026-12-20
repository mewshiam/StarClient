package io.github.mewshiam.starclient.app.ui.workspace

import io.github.mewshiam.starclient.protocol.SessionSnapshot
import io.github.mewshiam.starclient.protocol.Ts3Participant

internal fun otherParticipantsInCurrentChannel(snapshot: SessionSnapshot): List<Ts3Participant> {
    val currentChannelId = snapshot.currentChannelId ?: return emptyList()
    val ownId = snapshot.ownClientId
    return snapshot.participants.filter { it.channelId == currentChannelId && it.id != ownId }
}

internal fun shouldConfirmChannelSwitch(
    confirmEnabled: Boolean,
    snapshot: SessionSnapshot,
    targetChannelId: Int,
): Boolean {
    if (!confirmEnabled) return false
    val currentChannelId = snapshot.currentChannelId ?: return false
    if (targetChannelId == currentChannelId) return false
    return otherParticipantsInCurrentChannel(snapshot).isNotEmpty()
}
