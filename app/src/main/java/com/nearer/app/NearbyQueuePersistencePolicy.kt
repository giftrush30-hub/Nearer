package com.nearer.app

import java.util.concurrent.Executors

/**
 * A process-wide FIFO writer shared across Activity recreation. Queue reads use the
 * same executor so a restore cannot race a previously queued durable write.
 */
internal object NearbyQueuePersistence {
    val executor = Executors.newSingleThreadExecutor()
}

/**
 * Guards side effects that are only safe after the newest queue snapshot is durable.
 * A stale successful write is not sufficient: a newer snapshot may still be pending.
 */
internal object NearbyQueuePersistencePolicy {
    fun mayProceed(saveSucceeded: Boolean, snapshotRevision: Long, latestRevision: Long): Boolean =
        saveSucceeded && snapshotRevision == latestRevision

    fun mayDeleteRecoveryArchive(saveSucceeded: Boolean): Boolean = saveSucceeded
}
