package com.nearer.app

/**
 * Namespaces local Wallet records under the already-persisted NeaRer profile.
 *
 * This is a local data-partition key only. A public NeaRer ID is not a secret,
 * credential, proof of account ownership, or authorisation for money movement.
 */
internal object WalletOwnerIdentity {
    private const val PREFIX = "nearer-profile:"

    fun fromPublicId(publicId: String?): String? {
        val normalized = NeaRerIdentity.normalize(publicId) ?: return null
        return PREFIX + normalized
    }
}
