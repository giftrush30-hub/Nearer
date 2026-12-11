package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerLocalContactMatchPolicyTest {
    private val peerA = "23456789ABCD"
    private val peerB = "3456789ABCDE"

    @Test fun matchesExactNormalizedNumbersWithoutNameMatching() {
        val matches = NeaRerLocalContactMatchPolicy.match(
            listOf(
                NeaRerLocalContactMatchPolicy.LocalPhone(1L, "Ada", "+234 801-234-5678"),
                NeaRerLocalContactMatchPolicy.LocalPhone(2L, "Grace", "08099999999")
            ),
            mapOf(peerA to "2348012345678")
        )
        assertEquals(listOf(NeaRerLocalContactMatch(1L, "Ada", peerA)), matches)
    }

    @Test fun refusesAmbiguousNumberSharedByMultipleVerifiedPeers() {
        val matches = NeaRerLocalContactMatchPolicy.match(
            listOf(NeaRerLocalContactMatchPolicy.LocalPhone(1L, "Ada", "08012345678")),
            mapOf(peerA to "2348012345678", peerB to "08012345678")
        )
        assertTrue(matches.isEmpty())
    }

    @Test fun deduplicatesRepeatedPhoneRowsForSameContactAndPeer() {
        val matches = NeaRerLocalContactMatchPolicy.match(
            listOf(
                NeaRerLocalContactMatchPolicy.LocalPhone(1L, "Ada", "08012345678"),
                NeaRerLocalContactMatchPolicy.LocalPhone(1L, "Ada", "+234 801 234 5678")
            ),
            mapOf(peerA to "2348012345678")
        )
        assertEquals(1, matches.size)
    }

    @Test fun doesNotMatchByDisplayNameOrPartialNumber() {
        val matches = NeaRerLocalContactMatchPolicy.match(
            listOf(
                NeaRerLocalContactMatchPolicy.LocalPhone(1L, "Ada", "080123"),
                NeaRerLocalContactMatchPolicy.LocalPhone(2L, "Ada", "08000000000")
            ),
            mapOf(peerA to "2348012345678")
        )
        assertTrue(matches.isEmpty())
    }
}
