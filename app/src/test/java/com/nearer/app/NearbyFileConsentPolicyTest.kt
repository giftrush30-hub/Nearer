package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyFileConsentPolicyTest {
    private val hash = "a".repeat(64)
    private val grant = NearbyFileConsentGrant(
        endpointId = "endpoint-A",
        peerId = "nearer-peer-A",
        transferId = "b".repeat(64),
        fileName = "family-video.mp4",
        sizeBytes = 8_192L,
        sha256 = hash,
        expiresAtMillis = 10_000L
    )

    private fun matches(
        endpoint: String = grant.endpointId,
        peer: String = grant.peerId,
        transfer: String = grant.transferId,
        name: String = grant.fileName,
        size: Long = grant.sizeBytes,
        digest: String = grant.sha256,
        now: Long = 9_999L
    ) = NearbyFileConsentPolicy.matches(
        grant, endpoint, peer, transfer, name, size, digest, now
    )

    @Test fun exactApprovedFileMatches() {
        assertTrue(matches())
    }

    @Test fun digestComparisonIsCaseInsensitive() {
        assertTrue(matches(digest = hash.uppercase()))
    }

    @Test fun wrongEndpointIsRejected() {
        assertFalse(matches(endpoint = "endpoint-B"))
    }

    @Test fun wrongStablePeerIsRejected() {
        assertFalse(matches(peer = "nearer-peer-B"))
    }

    @Test fun wrongTransferIdIsRejected() {
        assertFalse(matches(transfer = "c".repeat(64)))
    }

    @Test fun changedFileNameIsRejected() {
        assertFalse(matches(name = "different.mp4"))
    }

    @Test fun changedSizeIsRejected() {
        assertFalse(matches(size = grant.sizeBytes + 1L))
    }

    @Test fun changedOrMalformedDigestIsRejected() {
        assertFalse(matches(digest = "d".repeat(64)))
        assertFalse(matches(digest = "not-a-sha256"))
    }

    @Test fun expiredGrantIsRejected() {
        assertFalse(matches(now = grant.expiresAtMillis + 1L))
    }

    @Test fun grantIsValidAtExpiryBoundary() {
        assertTrue(matches(now = grant.expiresAtMillis))
    }

    @Test fun negativeSizeAndBlankIdentityAreRejected() {
        assertFalse(matches(size = -1L))
        assertFalse(matches(peer = " "))
    }
}
