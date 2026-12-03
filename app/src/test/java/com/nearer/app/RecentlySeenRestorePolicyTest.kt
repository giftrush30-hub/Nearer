package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentlySeenRestorePolicyTest {
    @Test
    fun keepsRestoredPeersAndAppendsNewLivePeers() {
        val merged = RecentlySeenRestorePolicy.merge(
            linkedMapOf("peer-a" to "old-a", "peer-b" to "old-b"),
            linkedMapOf("peer-c" to "live-c")
        )

        assertEquals(listOf("peer-a", "peer-b", "peer-c"), merged.keys.toList())
    }

    @Test
    fun livePeerValueWinsWithoutMovingItsOriginalPosition() {
        val merged = RecentlySeenRestorePolicy.merge(
            linkedMapOf("peer-a" to "restored-a", "peer-b" to "restored-b"),
            linkedMapOf("peer-a" to "live-a")
        )

        assertEquals("live-a", merged["peer-a"])
        assertEquals(listOf("peer-a", "peer-b"), merged.keys.toList())
    }

    @Test
    fun emptySnapshotsRemainEmpty() {
        assertEquals(emptyMap<String, String>(), RecentlySeenRestorePolicy.merge(emptyMap<String, String>(), emptyMap<String, String>()))
    }

    @Test
    fun doesNotMutateEitherInputMap() {
        val restored = linkedMapOf("peer-a" to "restored")
        val live = linkedMapOf("peer-a" to "live", "peer-b" to "new")

        RecentlySeenRestorePolicy.merge(restored, live)

        assertEquals(mapOf("peer-a" to "restored"), restored)
        assertEquals(mapOf("peer-a" to "live", "peer-b" to "new"), live)
    }
}
