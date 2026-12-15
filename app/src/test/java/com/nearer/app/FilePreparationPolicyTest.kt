package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilePreparationPolicyTest {
    @Test fun directModeRemainsValidOnlyWhileStillInDirectMode() {
        assertTrue(FilePreparationPolicy.sameConnection(false, null, false, null))
        assertFalse(FilePreparationPolicy.sameConnection(false, null, true, "peer-a"))
    }

    @Test fun nearbyModeRequiresTheSameStablePeer() {
        assertTrue(FilePreparationPolicy.sameConnection(true, "peer-a", true, "peer-a"))
        assertFalse(FilePreparationPolicy.sameConnection(true, "peer-a", true, "peer-b"))
        assertFalse(FilePreparationPolicy.sameConnection(true, "peer-a", false, null))
    }

    @Test fun nearbySendCannotBorrowAnotherConnectedPeersRoute() {
        // The selected peer B is offline while peer A remains generally connected.
        assertFalse(FilePreparationPolicy.sameConnection(true, "peer-b", false, "peer-a"))
        assertFalse(FilePreparationPolicy.sameConnection(true, "peer-b", true, "peer-a"))
    }

    @Test fun nearbyModeRejectsMissingIdentity() {
        assertFalse(FilePreparationPolicy.sameConnection(true, null, true, null))
        assertFalse(FilePreparationPolicy.sameConnection(true, "", true, "peer-a"))
    }

    @Test fun directModeRequiresTheOriginalSocketInstance() {
        val original = Any()
        assertTrue(FilePreparationPolicy.sameDirectConnection(original, original))
        assertFalse(FilePreparationPolicy.sameDirectConnection(original, Any()))
        assertFalse(FilePreparationPolicy.sameDirectConnection(null, null))
    }
}
