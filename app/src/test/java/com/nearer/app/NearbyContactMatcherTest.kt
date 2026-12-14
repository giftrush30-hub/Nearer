package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyContactMatcherTest {
    @Test fun convertsNigerianLocalAndInternationalFormatsToOneCanonicalNumber() {
        assertEquals("2348031234567", NearbyContactMatcher.normalizePhoneNumber("0803 123 4567"))
        assertEquals("2348031234567", NearbyContactMatcher.normalizePhoneNumber("+234 803-123-4567"))
        assertEquals("2348031234567", NearbyContactMatcher.normalizePhoneNumber("00234 803 123 4567"))
    }

    @Test fun matchesOnlyVerifiedNearbyPeersWhoHaveSharedTheirNumber() {
        val matches = NearbyContactMatcher.match(
            contacts = listOf(
                NearbyContactEntry("Ada", "0803 123 4567"),
                NearbyContactEntry("Unknown", "0809 000 0000")
            ),
            verifiedPeerPhones = mapOf("23456789ABCD" to "+2348031234567"),
            nearbyPeerNames = mapOf("23456789ABCD" to "Ada NeaRer")
        )
        assertEquals(1, matches.size)
        assertEquals("Ada", matches.single().contactName)
        assertEquals("23456789ABCD", matches.single().peerId)
    }

    @Test fun doesNotMatchSavedOfflineOrUnverifiedPeers() {
        val matches = NearbyContactMatcher.match(
            contacts = listOf(NearbyContactEntry("Ada", "0803 123 4567")),
            verifiedPeerPhones = mapOf(
                "23456789ABCD" to "2348031234567",
                "23456789ABCE" to "2348031234567"
            ),
            nearbyPeerNames = mapOf("23456789ABCD" to "Ada NeaRer")
        )
        assertTrue(matches.isEmpty())
    }

    @Test fun rejectsAmbiguousDuplicatePhoneNumbersRatherThanGuessing() {
        val matches = NearbyContactMatcher.match(
            contacts = listOf(NearbyContactEntry("Ada", "0803 123 4567")),
            verifiedPeerPhones = mapOf(
                "23456789ABCD" to "2348031234567",
                "23456789ABCE" to "2348031234567"
            ),
            nearbyPeerNames = mapOf(
                "23456789ABCD" to "Peer one",
                "23456789ABCE" to "Peer two"
            )
        )
        assertTrue(matches.isEmpty())
    }
}
