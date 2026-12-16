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

    /** Peer-wide state may be withdrawn only after an authenticated final endpoint loss. */
    fun shouldWithdrawPeerState(
        wasAuthenticated: Boolean,
        hasOtherAuthenticatedEndpoint: Boolean
    ): Boolean = wasAuthenticated && !hasOtherAuthenticatedEndpoint

    /** True when any supplied authenticated endpoint represents this stable person. */
    fun hasConnectedEndpointForPeer(
        peerId: String?,
        endpointPeerIds: Map<String, String>
    ): Boolean {
        val target = NeaRerIdentity.normalize(peerId) ?: return false
        return endpointPeerIds.values.any { NeaRerIdentity.normalize(it) == target }
    }

    /**
     * True when another authenticated endpoint still represents the same stable person.
     * The supplied map must contain authenticated endpoints only.
     */
    fun hasOtherConnectedEndpoint(
        disconnectedEndpointId: String,
        disconnectedPeerId: String?,
        endpointPeerIds: Map<String, String>
    ): Boolean {
        val disconnected = NeaRerIdentity.normalize(disconnectedPeerId) ?: return false
        return endpointPeerIds.any { (endpointId, peerId) ->
            endpointId != disconnected && NeaRerIdentity.normalize(peerId) == disconnected
        }
    }

    /** True only when the active endpoint is live and belongs to the selected stable identity. */
    fun isSelectedPeerDirectlyConnected(
        selectedPeerId: String?,
        activePeerId: String?,
        activeEndpointId: String?,
        connectedEndpointIds: Set<String>
    ): Boolean {
        if (activeEndpointId.isNullOrBlank() || activeEndpointId !in connectedEndpointIds) return false
        val active = NeaRerIdentity.normalize(activePeerId) ?: return false
        val rawSelected = selectedPeerId?.trim().orEmpty()
        val selected = if (rawSelected.isEmpty()) null else NeaRerIdentity.normalize(rawSelected) ?: return false
        return selected == null || selected == active
    }

    /** Finds the live endpoint for one selected stable person, never a different connected peer. */
    fun endpointForPeer(selectedPeerId: String?, endpointPeerIds: Map<String, String>): String? {
        val selected = NeaRerIdentity.normalize(selectedPeerId) ?: return null
        return endpointPeerIds.entries
            .filter { (_, peerId) -> NeaRerIdentity.normalize(peerId) == selected }
            .minByOrNull { it.key }?.key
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
