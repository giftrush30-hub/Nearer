package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletDomainTest {
    @Test
    fun ngnDecimalParsingUsesKoboWithoutFloatingPoint() {
        assertEquals(123456L, WalletMoney.parseDecimal("1234.56", WalletCurrency.NGN).minorUnits)
        assertEquals("1234.56", WalletMoney.ofMinorUnits(123456L, WalletCurrency.NGN).toDecimalString())
        assertEquals("0.05", WalletMoney.ofMinorUnits(5L, WalletCurrency.NGN).toDecimalString())
    }

    @Test
    fun rejectsInvalidPrecisionNegativeAndMalformedAmounts() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletMoney.parseDecimal("1.001", WalletCurrency.NGN)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletMoney.parseDecimal("-1.00", WalletCurrency.NGN)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletMoney.parseDecimal("1,000.00", WalletCurrency.NGN)
        }
        assertEquals(100L, WalletMoney.parseDecimal(" 1.00 ", WalletCurrency.NGN).minorUnits)
    }

    @Test
    fun arithmeticRejectsCurrencyMismatchAndOverflow() {
        val oneNaira = WalletMoney.ofMinorUnits(100L, WalletCurrency.NGN)
        val oneDollar = WalletMoney.ofMinorUnits(100L, WalletCurrency.USD)
        assertThrows(IllegalArgumentException::class.java) { oneNaira.plus(oneDollar) }
        assertThrows(ArithmeticException::class.java) {
            WalletMoney.ofMinorUnits(Long.MAX_VALUE, WalletCurrency.NGN)
                .plus(WalletMoney.ofMinorUnits(1L, WalletCurrency.NGN))
        }
    }

    @Test
    fun balancedJournalPassesAndUnbalancedJournalFails() {
        val amount = WalletMoney.ofMinorUnits(2500L, WalletCurrency.NGN)
        val balanced = WalletJournal(
            "journal-1",
            listOf(
                WalletLedgerEntry("customer-liability", WalletEntryDirection.DEBIT, amount),
                WalletLedgerEntry("settlement-clearing", WalletEntryDirection.CREDIT, amount)
            )
        )
        assertTrue(balanced.validateBalanced())
        balanced.requireBalanced()

        val unbalanced = WalletJournal(
            "journal-2",
            listOf(
                WalletLedgerEntry("customer-liability", WalletEntryDirection.DEBIT, amount),
                WalletLedgerEntry(
                    "settlement-clearing",
                    WalletEntryDirection.CREDIT,
                    WalletMoney.ofMinorUnits(2499L, WalletCurrency.NGN)
                )
            )
        )
        assertFalse(unbalanced.validateBalanced())
        assertThrows(IllegalArgumentException::class.java) { unbalanced.requireBalanced() }
    }

    @Test
    fun journalBalancesEachCurrencyIndependentlyAndAvoidsLongOverflow() {
        val ngn = WalletMoney.ofMinorUnits(Long.MAX_VALUE, WalletCurrency.NGN)
        val usd = WalletMoney.ofMinorUnits(100L, WalletCurrency.USD)
        val journal = WalletJournal(
            "multi-currency",
            listOf(
                WalletLedgerEntry("ngn-a", WalletEntryDirection.DEBIT, ngn),
                WalletLedgerEntry("ngn-b", WalletEntryDirection.CREDIT, ngn),
                WalletLedgerEntry("usd-a", WalletEntryDirection.DEBIT, usd),
                WalletLedgerEntry("usd-b", WalletEntryDirection.CREDIT, usd)
            )
        )
        assertTrue(journal.validateBalanced())
    }

    @Test
    fun journalRejectsSingleEntryAndZeroOrNegativePosting() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletJournal(
                "single",
                listOf(WalletLedgerEntry("cash", WalletEntryDirection.DEBIT, WalletMoney.ofMinorUnits(1, WalletCurrency.NGN)))
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletLedgerEntry("cash", WalletEntryDirection.DEBIT, WalletMoney.ofMinorUnits(0, WalletCurrency.NGN))
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletLedgerEntry("cash", WalletEntryDirection.CREDIT, WalletMoney.ofMinorUnits(-1, WalletCurrency.NGN))
        }
    }

    @Test
    fun paymentMustFollowExplicitConfirmationAndSubmissionLifecycle() {
        assertEquals(
            WalletPaymentState.REQUIRES_USER_CONFIRMATION,
            WalletPaymentStateMachine.transition(WalletPaymentState.DRAFT, WalletPaymentEvent.REQUEST_CONFIRMATION)
        )
        assertEquals(
            WalletPaymentState.READY_TO_SUBMIT,
            WalletPaymentStateMachine.transition(
                WalletPaymentState.REQUIRES_USER_CONFIRMATION,
                WalletPaymentEvent.CONFIRM
            )
        )
        assertEquals(
            WalletPaymentState.SUBMITTED,
            WalletPaymentStateMachine.transition(WalletPaymentState.READY_TO_SUBMIT, WalletPaymentEvent.SUBMIT)
        )
        assertEquals(
            WalletPaymentState.PENDING_PROVIDER,
            WalletPaymentStateMachine.transition(
                WalletPaymentState.SUBMITTED,
                WalletPaymentEvent.PROVIDER_PENDING,
                authoritativeConfirmation = true
            )
        )
    }

    @Test
    fun clientCannotMarkPaymentSuccessfulWithoutAuthoritativeConfirmation() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletPaymentStateMachine.transition(
                WalletPaymentState.PENDING_PROVIDER,
                WalletPaymentEvent.PROVIDER_SUCCEEDED
            )
        }
        assertEquals(
            WalletPaymentState.SUCCEEDED,
            WalletPaymentStateMachine.transition(
                WalletPaymentState.PENDING_PROVIDER,
                WalletPaymentEvent.PROVIDER_SUCCEEDED,
                authoritativeConfirmation = true
            )
        )
    }

    @Test
    fun ambiguousProviderOutcomeMustBeReviewedAndCannotBeBlindlyRetried() {
        val review = WalletPaymentStateMachine.transition(
            WalletPaymentState.SUBMITTED,
            WalletPaymentEvent.FLAG_FOR_REVIEW
        )
        assertEquals(WalletPaymentState.REVIEW_REQUIRED, review)
        assertThrows(IllegalStateException::class.java) {
            WalletPaymentStateMachine.transition(review, WalletPaymentEvent.SUBMIT)
        }
        assertEquals(
            WalletPaymentState.PENDING_PROVIDER,
            WalletPaymentStateMachine.transition(
                review,
                WalletPaymentEvent.RESOLVE_AS_PENDING,
                authoritativeConfirmation = true
            )
        )
    }

    @Test
    fun terminalStatesRejectIllegalTransitionsAndReversalIsSeparate() {
        val succeeded = WalletPaymentStateMachine.transition(
            WalletPaymentState.SUBMITTED,
            WalletPaymentEvent.PROVIDER_SUCCEEDED,
            authoritativeConfirmation = true
        )
        assertEquals(
            WalletPaymentState.REVERSED,
            WalletPaymentStateMachine.transition(
                succeeded,
                WalletPaymentEvent.REVERSE,
                authoritativeConfirmation = true
            )
        )
        assertThrows(IllegalStateException::class.java) {
            WalletPaymentStateMachine.transition(WalletPaymentState.FAILED, WalletPaymentEvent.SUBMIT)
        }
        assertThrows(IllegalStateException::class.java) {
            WalletPaymentStateMachine.transition(WalletPaymentState.CANCELLED, WalletPaymentEvent.CONFIRM)
        }
    }

    @Test
    fun idempotencyIdentityRequiresStableScopedSafeKey() {
        val identity = WalletIdempotencyIdentity("nearer-user-1", "transfer-42", "wallet.transfer:123456789")
        assertEquals("transfer-42", identity.operationId)
        assertThrows(IllegalArgumentException::class.java) {
            WalletIdempotencyIdentity("user", "transfer", "short")
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletIdempotencyIdentity("", "transfer", "wallet.transfer:123456789")
        }
    }
}
