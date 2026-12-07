package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class ChatExpiryEnvelopeTest {
    @Test fun carriesSenderExpiryAcrossDevices() {
        val encoded = ChatExpiryEnvelope.encode("hello", 5_000L)!!
        val decoded = ChatExpiryEnvelope.decode(encoded, 1_000L)!!
        assertEquals("hello", decoded.body)
        assertEquals(5_000L, decoded.expiresAtMillis)
        assertFalse(decoded.alreadyExpired)
    }

    @Test fun keepsNonExpiringLegacyMessagesCompatible() {
        val decoded = ChatExpiryEnvelope.decode("hello", 1_000L)!!
        assertEquals("hello", decoded.body)
        assertNull(decoded.expiresAtMillis)
        assertFalse(decoded.alreadyExpired)
    }

    @Test fun explicitlyPreservesSenderChoiceToDisableExpiry() {
        val encoded = ChatExpiryEnvelope.encode("keep this", null)!!
        val decoded = ChatExpiryEnvelope.decode(encoded, 9_000L)!!
        assertTrue(decoded.hasSenderPolicy)
        assertNull(decoded.expiresAtMillis)
        assertFalse(decoded.alreadyExpired)
    }

    @Test fun marksExpiredOfflineMessagesForDiscard() {
        val encoded = ChatExpiryEnvelope.encode("old", 5_000L)!!
        assertTrue(ChatExpiryEnvelope.decode(encoded, 5_000L)!!.alreadyExpired)
    }

    @Test fun rejectsExpiryBeyondSupportedHorizon() {
        val farFuture = ChatExpiryEnvelope.encode("message", Long.MAX_VALUE)!!
        assertNull(ChatExpiryEnvelope.decode(farFuture, 1_000L))
    }

    @Test fun rejectsMalformedOrOversizedEnvelopes() {
        assertNull(ChatExpiryEnvelope.decode("NR_EXPIRY_V1:nope:hello", 1L))
        assertNull(ChatExpiryEnvelope.decode("NR_EXPIRY_V1:10:", 1L))
        assertNull(ChatExpiryEnvelope.encode(" ", 10L))
    }
}
