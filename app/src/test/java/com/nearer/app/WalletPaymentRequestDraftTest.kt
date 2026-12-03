package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class WalletPaymentRequestDraftTest {
    private val terms = WalletPaymentRequestTerms(
        requesterPublicId = "nearer-user-42",
        targetPublicId = "nearer-user-77",
        amount = WalletMoney.ofMinorUnits(125_000L, WalletCurrency.NGN),
        note = "School fees contribution"
    )

    private fun draft() = WalletPaymentRequestDraft(
        requestId = "request-0001",
        ownerId = "local-owner-partition",
        terms = terms,
        createdAtEpochMillis = 1_000L,
        expiresAtEpochMillis = 10_000L
    )

    @Test
    fun draftCannotCreateSharePayloadUntilExplicitlyPrepared() {
        assertThrows(IllegalArgumentException::class.java) {
            draft().createSharePayload(2_000L)
        }
        assertEquals(
            WalletPaymentRequestDecision.EDIT_OR_REVIEW,
            draft().evaluate(2_000L)
        )
    }

    @Test
    fun preparingBuildsSharePayloadButDoesNotSendOrCreatePayment() {
        val prepared = draft().prepareForSharing(2_000L)
        val payload = prepared.createSharePayload(2_001L)

        assertEquals("NEARER_PAYMENT_REQUEST", payload.kind)
        assertEquals("nearer-user-42", payload.requesterPublicId)
        assertEquals(125_000L, payload.amountMinorUnits)
        assertEquals("NGN", payload.currencyCode)
        assertFalse(payload.isPaymentInstruction)
        assertTrue(payload.requiresRecipientReview)
        assertTrue(payload.requiresExplicitPayerAction)
        assertEquals(
            WalletPaymentRequestDecision.READY_FOR_USER_INITIATED_SHARE,
            prepared.evaluate(2_001L)
        )
    }

    @Test
    fun localOwnerPartitionIsNeverIncludedInSharePayload() {
        val payload = draft().prepareForSharing(2_000L).createSharePayload(2_001L)
        assertFalse(payload.toString().contains("local-owner-partition"))
    }

    @Test
    fun openAmountRequestsAreSupportedWithAnExplicitCurrency() {
        val openRequest = WalletPaymentRequestTerms(
            requesterPublicId = "nearer-user-42",
            amount = null,
            currency = WalletCurrency.NGN,
            note = "Contribute what you can"
        )
        val payload = draft().copy(terms = openRequest)
            .prepareForSharing(2_000L)
            .createSharePayload(2_001L)
        assertNull(payload.amountMinorUnits)
        assertEquals("NGN", payload.currencyCode)
    }

    @Test
    fun changedAmountCurrencyAndTargetAreValidated() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletPaymentRequestTerms(
                requesterPublicId = "nearer-user-42",
                amount = WalletMoney.ofMinorUnits(100L, WalletCurrency.USD),
                currency = WalletCurrency.NGN
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletPaymentRequestTerms(requesterPublicId = "ab")
        }
        assertThrows(IllegalArgumentException::class.java) {
            terms.copy(targetPublicId = "invalid id")
        }
        assertThrows(IllegalArgumentException::class.java) {
            terms.copy(note = "x".repeat(161))
        }
    }

    @Test
    fun userCannotRequestMoneyFromTheirOwnId() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletPaymentRequestTerms(
                requesterPublicId = "nearer-user-42",
                targetPublicId = "nearer-user-42"
            )
        }
    }

    @Test
    fun shareCardRejectsInvalidIdsAndControlCharacters() {
        val valid = draft().prepareForSharing(2_000L).createSharePayload(2_001L)
        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(requesterPublicId = "bad id")
        }
        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(targetPublicId = valid.requesterPublicId)
        }
        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(note = "hello\\nthere")
        }
    }

    @Test
    fun expiryPreventsPreparationAndPayloadCreation() {
        assertThrows(IllegalArgumentException::class.java) {
            draft().prepareForSharing(10_000L)
        }
        val prepared = draft().prepareForSharing(2_000L)
        assertEquals(
            WalletPaymentRequestDecision.EXPIRED,
            prepared.evaluate(10_000L)
        )
        assertThrows(IllegalArgumentException::class.java) {
            prepared.createSharePayload(10_000L)
        }
    }

    @Test
    fun futureReviewTimeCannotMakeARequestReadyEarly() {
        val notYetReviewed = draft().copy(
            state = WalletPaymentRequestState.READY_TO_SHARE,
            preparedAtEpochMillis = 5_000L
        )

        assertEquals(
            WalletPaymentRequestDecision.EDIT_OR_REVIEW,
            notYetReviewed.evaluate(4_000L)
        )
        assertThrows(IllegalArgumentException::class.java) {
            notYetReviewed.createSharePayload(4_000L)
        }
    }

    @Test
    fun cancellationIsTerminalAndCannotProducePayload() {
        val cancelled = draft().prepareForSharing(2_000L).cancel()
        assertEquals(WalletPaymentRequestState.CANCELLED, cancelled.state)
        assertEquals(
            WalletPaymentRequestDecision.CANCELLED,
            cancelled.evaluate(3_000L)
        )
        assertThrows(IllegalArgumentException::class.java) {
            cancelled.createSharePayload(3_000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            cancelled.cancel()
        }
    }

    @Test
    fun controlCharactersAndInvalidRequestTimesAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            terms.copy(note = "hello\nforged")
        }
        assertThrows(IllegalArgumentException::class.java) {
            draft().copy(expiresAtEpochMillis = 1_000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            draft().prepareForSharing(999L)
        }
    }
}
