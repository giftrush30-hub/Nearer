package com.nearer.app

/** Stable-identity authorization for the current legacy Ludo room packet flow. */
internal object LudoPeerAuthorization {
    fun matches(
        expectedPeerId: String?,
        incomingPeerId: String?,
        expectedName: String?,
        incomingName: String?,
        allowLegacyNameFallback: Boolean
    ): Boolean {
        val expectedId = expectedPeerId?.trim().orEmpty()
        val incomingId = incomingPeerId?.trim().orEmpty()
        if (expectedId.isNotEmpty()) return incomingId.isNotEmpty() && expectedId == incomingId
        if (incomingId.isNotEmpty() || !allowLegacyNameFallback) return false
        return !expectedName.isNullOrBlank() && expectedName == incomingName
    }

    fun findRemoteColor(
        remotePeerIds: Map<LudoColor, String>,
        remoteNames: Map<LudoColor, String>,
        incomingPeerId: String?,
        incomingName: String?,
        allowLegacyNameFallback: Boolean
    ): LudoColor? {
        val incomingId = incomingPeerId?.trim().orEmpty()
        if (incomingId.isNotEmpty()) {
            return remotePeerIds.entries.singleOrNull { it.value.trim() == incomingId }?.key
        }
        if (!allowLegacyNameFallback) return null
        return remoteNames.entries.filter { it.value == incomingName }.map { it.key }.singleOrNull()
    }
}


/** Keeps a targeted private invitation bound to the stable identity it was sent to. */
internal object LudoInviteAdmissionPolicy {
    fun canAccept(restrictedPeerIds: Set<String>?, incomingPeerId: String?): Boolean {
        if (restrictedPeerIds == null) return true
        val peerId = incomingPeerId?.trim().orEmpty()
        return peerId.isNotEmpty() && peerId in restrictedPeerIds
    }

    fun afterAccept(restrictedPeerIds: Set<String>?, incomingPeerId: String?): Set<String>? {
        if (restrictedPeerIds == null) return null
        val peerId = incomingPeerId?.trim().orEmpty()
        return if (peerId.isEmpty()) restrictedPeerIds else restrictedPeerIds - peerId
    }
}
