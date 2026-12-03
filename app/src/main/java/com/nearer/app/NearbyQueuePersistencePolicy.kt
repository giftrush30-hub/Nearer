package com.nearer.app

/**
 * Guards side effects that are only safe after the newest queue snapshot is durable.
 * A stale successful write is not sufficient: a newer snapshot may still be pending.
 */
internal object NearbyQueuePersistencePolicy {
    fun mayProceed(saveSucceeded: Boolean, snapshotRevision: Long, latestRevision: Long): Boolean =
        saveSucceeded && snapshotRevision == latestRevision

    fun mayDeleteRecoveryArchive(saveSucceeded: Boolean): Boolean = saveSucceeded
}
