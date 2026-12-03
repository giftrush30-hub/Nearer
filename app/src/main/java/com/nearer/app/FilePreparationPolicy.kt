package com.nearer.app

/**
 * Prevents a delayed document-provider check from queuing files for a different peer
 * or transport mode than the one selected when the user started the operation.
 */
internal object FilePreparationPolicy {
    fun sameConnection(
        selectedForNearby: Boolean,
        expectedPeerId: String?,
        currentlyNearby: Boolean,
        currentPeerId: String?
    ): Boolean {
        if (selectedForNearby != currentlyNearby) return false
        if (!selectedForNearby) return true
        return !expectedPeerId.isNullOrBlank() && expectedPeerId == currentPeerId
    }

    /** Direct socket identity must not change while a provider is being checked. */
    fun sameDirectConnection(expectedSocket: Any?, currentSocket: Any?): Boolean =
        expectedSocket != null && expectedSocket === currentSocket
}
