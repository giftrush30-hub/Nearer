package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class WalletCommerceAccountingTest {
    private fun money(kobo: Long) = WalletMoney.ofMinorUnits(kobo, WalletCurrency.NGN)
    private fun account(id: String, role: WalletCommerceAccountRole, owner: String? = null) =
        WalletCommerceAccount(id, owner, role)

    @Test
    fun depositCreditsCustomerLiabilityButDoesNotCreateRevenue() {
        val journal = WalletCommerceJournalFactory.deposit(
            "deposit-1",
            account("provider-clearing", WalletCommerceAccountRole.PROVIDER_CLEARING_ASSET),
            account("customer-wallet", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "user-1"),
            money(500000)
        )
        assertTrue(journal.validateBalanced())
        assertEquals(2, journal.entries.size)
        assertTrue(journal.entries.none { it.accountId == "creator-revenue" })
    }

    @Test
    fun internalTransferBalancesWithoutProviderAccount() {
        val journal = WalletCommerceJournalFactory.internalTransfer(
            "transfer-1",
            account("wallet-a", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "a"),
            account("wallet-b", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "b"),
            null,
            money(200000)
        )
        assertTrue(journal.validateBalanced())
        assertEquals(2, journal.entries.size)
        assertEquals(200000L, journal.entries.first { it.direction == WalletEntryDirection.DEBIT }.amount.minorUnits)
    }

    @Test
    fun internalTransferRejectsSameOwnerOrUnownedWalletAccounts() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletCommerceJournalFactory.internalTransfer(
                "self-transfer",
                account("wallet-a", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "Owner-A"),
                account("wallet-b", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "owner-a"),
                null,
                money(1000)
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletCommerceJournalFactory.internalTransfer(
                "missing-owner",
                account("wallet-a", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "owner-a"),
                account("wallet-b", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY),
                null,
                money(1000)
            )
        }
    }

    @Test
    fun transferFeeIsExplicitAndSeparatelyCredited() {
        val journal = WalletCommerceJournalFactory.internalTransfer(
            "transfer-2",
            account("wallet-a", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "a"),
            account("wallet-b", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "b"),
            account("platform-revenue", WalletCommerceAccountRole.PLATFORM_REVENUE),
            money(200000),
            money(500)
        )
        assertTrue(journal.validateBalanced())
        assertEquals(200500L, journal.entries.first { it.accountId == "wallet-a" }.amount.minorUnits)
        assertEquals(500L, journal.entries.first { it.accountId == "platform-revenue" }.amount.minorUnits)
    }

    @Test
    fun rejectsFeeWithoutRevenueAccount() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletCommerceJournalFactory.internalTransfer(
                "transfer-3",
                account("wallet-a", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY),
                account("wallet-b", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY),
                null,
                money(1000),
                money(10)
            )
        }
    }

    @Test
    fun purchaseMustAllocateEveryKoboToSellerRightsHolderOrPlatform() {
        val journal = WalletCommerceJournalFactory.purchase(
            "purchase-1",
            account("customer", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "customer-owner"),
            account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE),
            listOf(
                account("seller", WalletCommerceAccountRole.SELLER_PAYABLE, "seller-owner") to money(97000),
                account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE) to money(3000)
            ),
            money(100000)
        )
        assertTrue(journal.validateBalanced())
        assertEquals(3, journal.entries.size)
    }

    @Test
    fun rejectsPurchaseAllocationShortfallAndCustomerLiabilityAsPayee() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletCommerceJournalFactory.purchase(
                "purchase-2",
                account("customer", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "customer-owner"),
                account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE),
                listOf(account("seller", WalletCommerceAccountRole.SELLER_PAYABLE, "seller-owner") to money(999)),
                money(1000)
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletCommerceJournalFactory.purchase(
                "purchase-3",
                account("customer", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "customer-owner"),
                account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE),
                listOf(account("another-customer", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY) to money(1000)),
                money(1000)
            )
        }
    }

    @Test
    fun purchaseMustIncludePlatformShareExactlyOnceAndOnlyAllowedPayees() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletCommerceJournalFactory.purchase(
                "purchase-no-platform",
                account("customer", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "customer-owner"),
                account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE),
                listOf(account("seller", WalletCommerceAccountRole.SELLER_PAYABLE, "seller-owner") to money(1000)),
                money(1000)
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletCommerceJournalFactory.purchase(
                "purchase-duplicate-platform",
                account("customer", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "customer-owner"),
                account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE),
                listOf(
                    account("seller", WalletCommerceAccountRole.SELLER_PAYABLE, "seller-owner") to money(900),
                    account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE) to money(50),
                    account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE) to money(50)
                ),
                money(1000)
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletCommerceJournalFactory.purchase(
                "purchase-invalid-payee",
                account("customer", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "customer-owner"),
                account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE),
                listOf(
                    account("seller", WalletCommerceAccountRole.SELLER_PAYABLE, "seller-owner") to money(900),
                    account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE) to money(50),
                    account("processing-fee", WalletCommerceAccountRole.PROCESSING_FEE_EXPENSE) to money(50)
                ),
                money(1000)
            )
        }
    }

    @Test
    fun depositRequiresAnIdentifiedCustomerAndDistinctLedgerAccounts() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletCommerceJournalFactory.deposit(
                "deposit-missing-owner",
                account("provider-clearing", WalletCommerceAccountRole.PROVIDER_CLEARING_ASSET),
                account("customer-wallet", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY),
                money(1000)
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletCommerceJournalFactory.deposit(
                "deposit-same-account",
                account("shared-account", WalletCommerceAccountRole.PROVIDER_CLEARING_ASSET),
                account("shared-account", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "customer-owner"),
                money(1000)
            )
        }
    }

    @Test
    fun purchaseRequiresIdentifiedCustomerAndSellerOrPublisherOwners() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletCommerceJournalFactory.purchase(
                "purchase-missing-customer-owner",
                account("customer", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY),
                account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE),
                listOf(
                    account("seller", WalletCommerceAccountRole.SELLER_PAYABLE, "seller-owner") to money(900),
                    account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE) to money(100)
                ),
                money(1000)
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletCommerceJournalFactory.purchase(
                "purchase-missing-seller-owner",
                account("customer", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "customer-owner"),
                account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE),
                listOf(
                    account("seller", WalletCommerceAccountRole.SELLER_PAYABLE) to money(900),
                    account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE) to money(100)
                ),
                money(1000)
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletCommerceJournalFactory.purchase(
                "purchase-owned-platform",
                account("customer", WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY, "customer-owner"),
                account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE, "individual-owner"),
                listOf(
                    account("seller", WalletCommerceAccountRole.SELLER_PAYABLE, "seller-owner") to money(900),
                    account("platform", WalletCommerceAccountRole.PLATFORM_REVENUE, "individual-owner") to money(100)
                ),
                money(1000)
            )
        }
    }

    @Test
    fun creatorEarningsExcludeDepositsAndInternalTransfers() {
        val statement = WalletCreatorEarningsStatement(
            "2026-12",
            listOf(
                WalletCreatorEarningLine("sale-1", WalletCreatorEarningLineType.PLATFORM_SALE_REVENUE, money(30000)),
                WalletCreatorEarningLine("deposit-1", WalletCreatorEarningLineType.CUSTOMER_DEPOSIT_EXCLUDED, money(500000)),
                WalletCreatorEarningLine("transfer-1", WalletCreatorEarningLineType.INTERNAL_TRANSFER_EXCLUDED, money(200000)),
                WalletCreatorEarningLine("refund-1", WalletCreatorEarningLineType.REFUND_OR_REVERSAL, money(2000)),
                WalletCreatorEarningLine("fee-1", WalletCreatorEarningLineType.PAYMENT_PROCESSING_FEE, money(500)),
                WalletCreatorEarningLine("seller-share-1", WalletCreatorEarningLineType.THIRD_PARTY_CONTENT_OR_SELLER_SHARE, money(5000))
            )
        )
        assertEquals(22500L, statement.netCreatorEarnings().minorUnits)
        assertEquals(700000L, statement.excludedCustomerFundTotal().minorUnits)
    }

    @Test
    fun rejectsDuplicateStatementReferencesToPreventDoubleCounting() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletCreatorEarningsStatement(
                "2026-12",
                listOf(
                    WalletCreatorEarningLine("same-ref", WalletCreatorEarningLineType.PLATFORM_SALE_REVENUE, money(100)),
                    WalletCreatorEarningLine("same-ref", WalletCreatorEarningLineType.PLATFORM_SALE_REVENUE, money(100))
                )
            )
        }
    }

    @Test
    fun statementCanShowNegativeNetAfterRefundsAndDeductions() {
        val statement = WalletCreatorEarningsStatement(
            "2026-12",
            listOf(WalletCreatorEarningLine("refund", WalletCreatorEarningLineType.REFUND_OR_REVERSAL, money(1000)))
        )
        assertEquals(-1000L, statement.netCreatorEarnings().minorUnits)
    }
}
