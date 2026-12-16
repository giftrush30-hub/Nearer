package com.nearer.app

/**
 * Immutable, peer-bound approval grant for one exact file offer.
 *
 * The transport owns grant lifetime and endpoint cleanup. This pure policy owns
 * the security-critical identity comparison so every incoming transport path
 * can apply exactly the same rules and JVM tests can exercise them directly.
 */
internal data class NearbyFileConsentGrant(
    val endpointId: String,
    val peerId: String,
    val transferId: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val expiresAtMillis: Long
)

internal object NearbyFileConsentPolicy {
    fun matches(
        grant: NearbyFileConsentGrant,
        endpointId: String,
        peerId: String,
        transferId: String,
        fileName: String,
        sizeBytes: Long,
        sha256: String,
        nowMillis: Long
    ): Boolean {
        if (nowMillis < 0L || grant.expiresAtMillis < nowMillis) return false
        if (endpointId.isBlank() || peerId.isBlank() || transferId.isBlank()) return false
        if (grant.endpointId != endpointId || grant.peerId != peerId) return false
        if (grant.transferId != transferId || grant.fileName != fileName) return false
        if (sizeBytes < 0L || grant.sizeBytes != sizeBytes) return false
        if (!sha256.matches(SHA256_PATTERN) || !grant.sha256.matches(SHA256_PATTERN)) return false
        return grant.sha256.equals(sha256, ignoreCase = true)
    }

    private val SHA256_PATTERN = Regex("^[a-fA-F0-9]{64}$")
}
