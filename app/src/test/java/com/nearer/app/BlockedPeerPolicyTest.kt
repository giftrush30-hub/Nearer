package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class BlockedPeerPolicyTest {
    @Test fun normalizesCurrentAndLegacyStableIdsButRejectsOtherFormats() {
        assertEquals("23456789ABCD", BlockedPeerPolicy.normalize(" 23456789abcd "))
        assertEquals("A1B2C3", BlockedPeerPolicy.normalize("a1b2c3"))
        assertNull(BlockedPeerPolicy.normalize(null))
        assertNull(BlockedPeerPolicy.normalize("endpoint-session-id"))
        assertNull(BlockedPeerPolicy.normalize("123"))
        assertNull(BlockedPeerPolicy.normalize("GGGGGG"))
        assertNull(BlockedPeerPolicy.normalize("0123456789abcdef0123456789abcdef"))
        assertNull(BlockedPeerPolicy.normalize("23456789ABCI"))
    }

    @Test fun blockedChecksUseStableIdentityNotDisplayNameOrEndpoint() {
        val blocked = setOf("23456789abcd")
        assertTrue(BlockedPeerPolicy.isBlocked("23456789ABCD", blocked))
        assertFalse(BlockedPeerPolicy.isBlocked("endpoint-session-id", blocked))
        assertFalse(BlockedPeerPolicy.isBlocked("23456789ABCE", blocked))
    }

    @Test fun addIsIdempotentAndDoesNotPersistInvalidIds() {
        val once = BlockedPeerPolicy.add("23456789abcd", emptySet())
        val twice = BlockedPeerPolicy.add("23456789ABCD", once)
        assertEquals(setOf("23456789ABCD"), twice)
        assertEquals(emptySet<String>(), BlockedPeerPolicy.add("not-an-id", emptySet()))
    }

    @Test fun addingCurrentIdentityCleansMalformedLegacyEntries() {
        assertEquals(
            setOf("23456789ABCD", "A1B2C3"),
            BlockedPeerPolicy.add("23456789ABCD", setOf("bad-entry", "a1b2c3"))
        )
    }
}
