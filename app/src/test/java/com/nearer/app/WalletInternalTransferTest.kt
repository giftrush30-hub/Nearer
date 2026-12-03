package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WalletInternalTransferTest {
    private val amount = WalletMoney.ofMinorUnits(125050L, WalletCurrency.NGN)
    private val fee = WalletMoney.ofMinorUnits(1000L, WalletCurrency.NGN)

    @Test
    fun validTransferCalculatesTotalDebitInKobo() {
        val intent = WalletInternalTransferIntent("transfer-001", "NR000001", "NR123456", amount, fee, "For lunch")
        assertEquals(126050L, intent.totalDebit().minorUnits)
        assertEquals(WalletCurrency.NGN, intent.totalDebit().currency)
    }

    @Test
    fun rejectsMissingRecipientZeroAmountAndNegativeFee() {
        assertThrows(IllegalArgumentException::class.java) { WalletInternalTransferIntent("t1", "NR000001", " ", amount, fee) }
        assertThrows(IllegalArgumentException::class.java) {
            WalletInternalTransferIntent("t2", "NR000001", "NR123456", WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN), fee)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletInternalTransferIntent("t3", "NR000001", "NR123456", amount, WalletMoney.ofMinorUnits(-1L, WalletCurrency.NGN))
        }
    }

    @Test
    fun rejectsSelfTransferAndOversizedNote() {
        assertThrows(IllegalArgumentException::class.java) { WalletInternalTransferIntent("t1", "NR123456", "nr123456", amount, fee) }
        assertThrows(IllegalArgumentException::class.java) { WalletInternalTransferIntent("t2", "NR000001", "NR123456", amount, fee, "x".repeat(121)) }
    }

    @Test
    fun rejectsNonNgnAndMismatchedFeeCurrency() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletInternalTransferIntent("t1", "NR000001", "NR123456", WalletMoney.ofMinorUnits(100L, WalletCurrency.USD), fee)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletInternalTransferIntent("t2", "NR000001", "NR123456", amount, WalletMoney.ofMinorUnits(10L, WalletCurrency.USD))
        }
    }

    @Test
    fun localTransferStatesNeverClaimSettlement() {
        assertEquals(6, WalletInternalTransferDraftState.values().size)
        assertEquals(false, WalletInternalTransferDraftState.values().any { it.name == "SUCCEEDED" })
    }
}
