package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WalletInternalTransferTest {
    private val amount = WalletMoney.ofMinorUnits(125050L, WalletCurrency.NGN)
    private val fee = WalletMoney.ofMinorUnits(1000L, WalletCurrency.NGN)

    @Test
    fun validTransferCalculatesTotalDebitInKobo() {
        val intent = WalletInternalTransferIntent("transfer-001", "234567", "ABCDEFGHJKLM", amount, fee, "For lunch")
        assertEquals(126050L, intent.totalDebit().minorUnits)
        assertEquals(WalletCurrency.NGN, intent.totalDebit().currency)
    }

    @Test
    fun rejectsMissingRecipientZeroAmountAndNegativeFee() {
        assertThrows(IllegalArgumentException::class.java) { WalletInternalTransferIntent("t1", "234567", " ", amount, fee) }
        assertThrows(IllegalArgumentException::class.java) {
            WalletInternalTransferIntent("t2", "234567", "ABCDEFGHJKLM", WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN), fee)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletInternalTransferIntent("t3", "234567", "ABCDEFGHJKLM", amount, WalletMoney.ofMinorUnits(-1L, WalletCurrency.NGN))
        }
    }

    @Test
    fun rejectsSelfTransferAndOversizedNote() {
        assertThrows(IllegalArgumentException::class.java) { WalletInternalTransferIntent("t1", "ABCDEF", "abcdef", amount, fee) }
        assertThrows(IllegalArgumentException::class.java) { WalletInternalTransferIntent("t2", "234567", "ABCDEFGHJKLM", amount, fee, "x".repeat(121)) }
    }

    @Test
    fun rejectsSelfTransferAfterIdNormalization() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletInternalTransferIntent("t-normalized", " abcdef ", "ABCDEF", amount, fee)
        }
    }

    @Test
    fun rejectsNonNgnAndMismatchedFeeCurrency() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletInternalTransferIntent("t1", "234567", "ABCDEFGHJKLM", WalletMoney.ofMinorUnits(100L, WalletCurrency.USD), fee)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletInternalTransferIntent("t2", "234567", "ABCDEFGHJKLM", amount, WalletMoney.ofMinorUnits(10L, WalletCurrency.USD))
        }
    }

    @Test
    fun rejectsInvalidSenderAndRecipientIds() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletInternalTransferIntent("t1", "not-an-id", "ABCDEFGHJKLM", amount, fee)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletInternalTransferIntent("t2", "234567", "not-an-id", amount, fee)
        }
    }

    @Test
    fun localTransferStatesNeverClaimSettlement() {
        assertEquals(6, WalletInternalTransferDraftState.values().size)
        assertEquals(false, WalletInternalTransferDraftState.values().any { it.name == "SUCCEEDED" })
    }
}
