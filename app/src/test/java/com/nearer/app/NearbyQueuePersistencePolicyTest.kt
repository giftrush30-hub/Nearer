package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyQueuePersistencePolicyTest {
    @Test fun failedSaveNeverAllowsTransferOrArchiveDeletion() {
        assertFalse(NearbyQueuePersistencePolicy.mayProceed(false, 4L, 4L))
        assertFalse(NearbyQueuePersistencePolicy.mayDeleteRecoveryArchive(false))
    }

    @Test fun successfulCurrentSnapshotAllowsNextAction() {
        assertTrue(NearbyQueuePersistencePolicy.mayProceed(true, 4L, 4L))
        assertTrue(NearbyQueuePersistencePolicy.mayDeleteRecoveryArchive(true))
    }

    @Test fun successfulButSupersededSnapshotCannotStartTransfer() {
        assertFalse(NearbyQueuePersistencePolicy.mayProceed(true, 4L, 5L))
    }

    @Test fun laterRevisionIsNotConfusedWithEarlierWrite() {
        assertFalse(NearbyQueuePersistencePolicy.mayProceed(true, 5L, 6L))
        assertTrue(NearbyQueuePersistencePolicy.mayProceed(true, 6L, 6L))
    }
}
