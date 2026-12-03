package com.nearer.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletPaymentRequestMessageCodecTest {
    private val payload = WalletPaymentRequestSharePayload(
        requestId = "request-0001",
        requesterPublicId = "234567ABCDEF",
        targetPublicId = "789ABC234DEF",
        amountMinorUnits = 125_000L,
        currencyCode = "NGN",
        currencyScale = 2,
        note = "School fees contribution",
        expiresAtEpochMillis = 20_000L
    )

    @Test
    fun authenticatedTargetCanDecodeARequestWithoutTurningItIntoPayment() {
        val encoded = WalletPaymentRequestMessageCodec.encode(payload, 2_000L)!!

        val decoded = WalletPaymentRequestMessageCodec.decode(
            encoded,
            authenticatedSenderId = "234567ABCDEF",
            localPublicId = "789ABC234DEF",
            nowEpochMillis = 2_001L
        )

        assertEquals(payload, decoded)
        assertFalse(decoded!!.isPaymentInstruction)
        assertTrue(decoded.requiresRecipientReview)
        assertTrue(decoded.requiresExplicitPayerAction)
    }

    @Test
    fun wrongAuthenticatedSenderCannotForgeRequesterIdentity() {
        val encoded = WalletPaymentRequestMessageCodec.encode(payload, 2_000L)!!

        assertNull(
            WalletPaymentRequestMessageCodec.decode(
                encoded,
                authenticatedSenderId = "ABCDEFG23456",
                localPublicId = "789ABC234DEF",
                nowEpochMillis = 2_001L
            )
        )
    }

    @Test
    fun requestAddressedToAnotherPersonIsRejected() {
        val encoded = WalletPaymentRequestMessageCodec.encode(payload, 2_000L)!!

        assertNull(
            WalletPaymentRequestMessageCodec.decode(
                encoded,
                authenticatedSenderId = "234567ABCDEF",
                localPublicId = "ABCDEFG23456",
                nowEpochMillis = 2_001L
            )
        )
    }

    @Test
    fun expiredRequestsAreNeitherEncodedNorAccepted() {
        assertNull(WalletPaymentRequestMessageCodec.encode(payload, 20_000L))
        val encoded = WalletPaymentRequestMessageCodec.encode(payload, 2_000L)!!
        assertNull(
            WalletPaymentRequestMessageCodec.decode(
                encoded,
                authenticatedSenderId = "234567ABCDEF",
                localPublicId = "789ABC234DEF",
                nowEpochMillis = 20_000L
            )
        )
    }

    @Test
    fun openAmountRequestRoundTripsWithoutInventingAnAmount() {
        val open = payload.copy(amountMinorUnits = null)
        val encoded = WalletPaymentRequestMessageCodec.encode(open, 2_000L)!!

        val decoded = WalletPaymentRequestMessageCodec.decode(
            encoded, "234567ABCDEF", "789ABC234DEF", 2_001L
        )

        assertNull(decoded?.amountMinorUnits)
        assertEquals("NGN", decoded?.currencyCode)
    }

    @Test
    fun unknownVersionsAndPaymentInstructionFlagsAreRejected() {
        val encoded = WalletPaymentRequestMessageCodec.encode(payload, 2_000L)!!
        val json = JSONObject(encoded.removePrefix("NR_WALLET_REQUEST:"))
            .put("version", 99)
        assertNull(
            WalletPaymentRequestMessageCodec.decode(
                "NR_WALLET_REQUEST:$json", "234567ABCDEF", "789ABC234DEF", 2_001L
            )
        )

        val forgedPayment = JSONObject(encoded.removePrefix("NR_WALLET_REQUEST:"))
            .put("isPaymentInstruction", true)
        assertNull(
            WalletPaymentRequestMessageCodec.decode(
                "NR_WALLET_REQUEST:$forgedPayment", "234567ABCDEF", "789ABC234DEF", 2_001L
            )
        )
    }

    @Test
    fun malformedOversizedAndUntrustedMessagesAreRejected() {
        assertNull(
            WalletPaymentRequestMessageCodec.decode(
                "NR_WALLET_REQUEST:{bad json}", "234567ABCDEF", "789ABC234DEF", 2_001L
            )
        )
        assertNull(
            WalletPaymentRequestMessageCodec.decode(
                "NR_WALLET_REQUEST:" + "x".repeat(2_100),
                "234567ABCDEF", "789ABC234DEF", 2_001L
            )
        )
        assertNull(
            WalletPaymentRequestMessageCodec.decode(
                "NR_WALLET_REQUEST:{}",
                "not-a-nearer-id", "789ABC234DEF", 2_001L
            )
        )
    }
}
