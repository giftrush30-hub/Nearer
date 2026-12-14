package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactIdentityDisclosureTest {
    private val peer = "23456789ABCD"

    @Test fun encodesAndDecodesAnOptedInPhoneOnlyForItsAuthenticatedIdentity() {
        val encoded = ContactIdentityDisclosureCodec.encode(peer, "+234 803-123-4567", true)!!
        val decoded = ContactIdentityDisclosureCodec.decode(encoded, peer)!!
        assertEquals(peer, decoded.peerId)
        assertTrue(decoded.optedIn)
        assertEquals("2348031234567", decoded.phoneDigits)
    }

    @Test fun rejectsIdentitySpoofingAndMalformedPhoneNumbers() {
        val encoded = ContactIdentityDisclosureCodec.encode(peer, "08031234567", true)!!
        assertNull(ContactIdentityDisclosureCodec.decode(encoded, "23456789ABCE"))
        assertNull(ContactIdentityDisclosureCodec.encode(peer, "123", true))
        assertNull(ContactIdentityDisclosureCodec.decode("NR_CONTACT_IDENTITY:{", peer))
    }

    @Test fun optedInConsentCanBeExchangedBeforeEitherPhoneNumberIsShared() {
        val consentOnly = ContactIdentityDisclosureCodec.encode(peer, "+234 803-123-4567", true, includePhone = false)!!
        val decoded = ContactIdentityDisclosureCodec.decode(consentOnly, peer)!!
        assertTrue(decoded.optedIn)
        assertNull(decoded.phoneDigits)
    }

    @Test fun optOutContainsNoPhoneNumber() {
        val encoded = ContactIdentityDisclosureCodec.encode(peer, "08031234567", false)!!
        val decoded = ContactIdentityDisclosureCodec.decode(encoded, peer)!!
        assertEquals(false, decoded.optedIn)
        assertNull(decoded.phoneDigits)
    }

    @Test fun matchesExactNormalizedNumbersAndRejectsAmbiguousMatches() {
        val phones = mapOf("23456789ABCD" to "2348031234567")
        assertEquals("23456789ABCD", ContactIdentityDisclosureCodec.findMatchingPeerId("+234 803 123 4567", phones))
        assertEquals("23456789ABCD", ContactIdentityDisclosureCodec.findMatchingPeerId("08031234567", phones))
        assertNull(ContactIdentityDisclosureCodec.findMatchingPeerId("+234 803 123 4567", phones + ("23456789ABCE" to "2348031234567")))
    }

    @Test fun rejectsShortAndLongNumbers() {
        assertNull(ContactIdentityDisclosureCodec.normalizePhoneNumber("123456"))
        assertNull(ContactIdentityDisclosureCodec.normalizePhoneNumber("1234567890123456"))
    }
    @Test fun rejectsPacketsThatDoNotCarryAnExplicitConsentChoice() {
        val missingConsent = ContactIdentityDisclosureCodec.PREFIX +
            """{"version":1,"peerId":"$peer","phone":"2348031234567"}"""
        val malformedOptOut = ContactIdentityDisclosureCodec.PREFIX +
            """{"version":1,"peerId":"$peer","optedIn":false,"phone":"2348031234567"}"""
        assertNull(ContactIdentityDisclosureCodec.decode(missingConsent, peer))
        assertNull(ContactIdentityDisclosureCodec.decode(malformedOptOut, peer))
    }

}
