package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WalletPaymentDraftTest {
    private val terms = WalletDraftTerms(
        recipientReference = "nearer-recipient-42",
        amount = WalletMoney.ofMinorUnits(25000L, WalletCurrency.NGN),
        fee = WalletMoney.ofMinorUnits(100L, WalletCurrency.NGN)
    )

    private fun draft() = WalletPaymentDraft(
        draftId = "draft-1",
        ownerId = "nearer-user-1",
        terms = terms,
        createdAtEpochMillis = 1_000L,
        expiresAtEpochMillis = 10_000L
    )

    @Test
    fun offlineDraftIsNeverMarkedReadyOrSent() {
        assertEquals(
            WalletDraftDecision.OFFLINE_NOT_SENT,
            draft().evaluate(terms, nowEpochMillis = 2_000L, isOnline = false)
        )
        val reviewed = draft().reviewCurrentTerms(2_000L, isOnline = true)
        assertEquals(
            WalletDraftDecision.OFFLINE_NOT_SENT,
            reviewed.evaluate(terms, nowEpochMillis = 3_000L, isOnline = false)
        )
    }

    @Test
    fun reconnectionRequiresFreshOnlineReviewBeforeExplicitSubmission() {
        val savedOfflineDraft = draft()
        assertEquals(
            WalletDraftDecision.REVIEW_REQUIRED,
            savedOfflineDraft.evaluate(terms, nowEpochMillis = 3_000L, isOnline = true)
        )
        val reviewed = savedOfflineDraft.reviewCurrentTerms(3_000L, isOnline = true)
        assertEquals(
            WalletDraftDecision.READY_FOR_EXPLICIT_SUBMISSION,
            reviewed.evaluate(terms, nowEpochMillis = 3_001L, isOnline = true)
        )
    }

    @Test
    fun changedRecipientAmountOrFeeInvalidatesPriorReview() {
        val reviewed = draft().reviewCurrentTerms(2_000L, isOnline = true)
        val changedRecipient = terms.copy(recipientReference = "different-recipient")
        val changedAmount = terms.copy(amount = WalletMoney.ofMinorUnits(26000L, WalletCurrency.NGN))
        val changedFee = terms.copy(fee = WalletMoney.ofMinorUnits(200L, WalletCurrency.NGN))

        listOf(changedRecipient, changedAmount, changedFee).forEach { changed ->
            assertEquals(
                WalletDraftDecision.REVIEW_REQUIRED,
                reviewed.evaluate(changed, nowEpochMillis = 2_100L, isOnline = true)
            )
        }
    }

    @Test
    fun expiryOverridesReviewAndPreventsReconfirmation() {
        val reviewed = draft().reviewCurrentTerms(2_000L, isOnline = true)
        assertEquals(
            WalletDraftDecision.EXPIRED,
            reviewed.evaluate(terms, nowEpochMillis = 10_000L, isOnline = true)
        )
        assertThrows(IllegalArgumentException::class.java) {
            reviewed.reviewCurrentTerms(10_000L, isOnline = true)
        }
    }

    @Test
    fun cannotReviewOfflineOrCreateInvalidTerms() {
        assertThrows(IllegalArgumentException::class.java) {
            draft().reviewCurrentTerms(2_000L, isOnline = false)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletDraftTerms(
                "recipient",
                WalletMoney.ofMinorUnits(100L, WalletCurrency.NGN),
                WalletMoney.ofMinorUnits(-1L, WalletCurrency.NGN)
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletDraftTerms(
                "recipient",
                WalletMoney.ofMinorUnits(100L, WalletCurrency.NGN),
                WalletMoney.ofMinorUnits(1L, WalletCurrency.USD)
            )
        }

        assertThrows(IllegalArgumentException::class.java) {
            WalletDraftTerms(
                "0123456789",
                WalletMoney.ofMinorUnits(100L, WalletCurrency.NGN),
                WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN)
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletDraftTerms(
                "recipient reference with spaces",
                WalletMoney.ofMinorUnits(100L, WalletCurrency.NGN),
                WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN)
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletDraftTerms(
                "r".repeat(129),
                WalletMoney.ofMinorUnits(100L, WalletCurrency.NGN),
                WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN)
            )
        }
    }
}
