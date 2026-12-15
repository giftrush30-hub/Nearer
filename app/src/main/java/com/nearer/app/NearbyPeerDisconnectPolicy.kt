package com.nearer.app

/**
 * Keeps department state scoped to the exact authenticated peer that disconnected.
 * Temporary Nearby endpoint IDs are never compared with stable NeaRer identities.
 */
internal object NearbyPeerDisconnectPolicy {
    fun isSamePeer(disconnectedPeerId: String?, candidatePeerId: String?): Boolean {
        val disconnected = NeaRerIdentity.normalize(disconnectedPeerId) ?: return false
        val candidate = NeaRerIdentity.normalize(candidatePeerId) ?: return false
        return disconnected == candidate
    }

    /** Finds the live endpoint for one selected stable person, never a different connected peer. */
    fun endpointForPeer(selectedPeerId: String?, endpointPeerIds: Map<String, String>): String? {
        val selected = NeaRerIdentity.normalize(selectedPeerId) ?: return null
        return endpointPeerIds.entries.firstOrNull { (_, peerId) ->
            NeaRerIdentity.normalize(peerId) == selected
        }?.key
    }

    fun shouldPauseLudo(
        disconnectedPeerId: String?,
        isHost: Boolean,
        hostPeerId: String?,
        remotePeerIds: List<String>
    ): Boolean {
        val disconnected = NeaRerIdentity.normalize(disconnectedPeerId) ?: return false
        val participants = if (isHost) remotePeerIds else listOfNotNull(hostPeerId)
        return participants.any { NeaRerIdentity.normalize(it) == disconnected }
    }
}
