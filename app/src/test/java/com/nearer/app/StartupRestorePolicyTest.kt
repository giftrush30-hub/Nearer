package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class StartupRestorePolicyTest {
    @Test fun keepsRestoredOrderAndAppendsLiveEntries() {
        assertEquals(
            listOf("a", "b", "c"),
            StartupRestorePolicy.mergeByKey(listOf("a", "b"), listOf("c")) { it }
        )
    }

    @Test fun liveValueWinsForMatchingKeyWithoutMovingItsPosition() {
        val merged = StartupRestorePolicy.mergeByKey(
            listOf("a:saved", "b:saved"),
            listOf("a:live", "c:live")
        ) { it.substringBefore(':') }
        assertEquals(listOf("a:live", "b:saved", "c:live"), merged)
    }

    @Test fun duplicateSnapshotKeysAreCollapsedAndLatestValueWins() {
        val merged = StartupRestorePolicy.mergeByKey(
            listOf("a:first", "b:only", "a:last"),
            emptyList<String>()
        ) { it.substringBefore(':') }
        assertEquals(listOf("a:last", "b:only"), merged)
    }

    @Test fun emptyLiveAndRestoredSnapshotsRemainEmpty() {
        assertEquals(emptyList<String>(), StartupRestorePolicy.mergeByKey(
            emptyList<String>(), emptyList<String>()
        ) { it })
    }
}
