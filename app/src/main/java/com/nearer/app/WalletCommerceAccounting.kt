package com.nearer.app

/**
 * Accounting projections for NeaRer Wallet commerce.
 *
 * These pure functions help validate proposed balanced journals and creator
 * statements. They are NOT a live ledger, do not persist money and must never
 * be used by Android to settle funds. The trusted, authorised backend must
 * create and commit the equivalent postings atomically.
 */
enum class WalletCommerceAccountRole {
    CUSTOMER_WALLET_LIABILITY,
    PROVIDER_CLEARING_ASSET,
    SELLER_PAYABLE,
    PUBLISHER_PAYABLE,
    PLATFORM_REVENUE,
    CREATOR_EARNINGS_PAYABLE,
    PROCESSING_FEE_EXPENSE,
    TAX_PAYABLE,
    REFUND_PAYABLE
}

data class WalletCommerceAccount(
    val accountId: String,
    val ownerId: String?,
    val role: WalletCommerceAccountRole,
    val valueClass: WalletValueClass = WalletValueClass.REAL_MONEY
) {
    init {
        require(accountId.isNotBlank()) { "Ledger account reference is required." }
        require(ownerId == null || ownerId.isNotBlank()) { "Account owner cannot be blank." }
    }
}

data class WalletCommercePosting(
    val account: WalletCommerceAccount,
    val direction: WalletEntryDirection,
    val amount: WalletMoney
) {
    init {
        require(amount.isPositive()) { "Posting amount must be greater than zero." }
        require(account.valueClass == WalletValueClass.REAL_MONEY) {
            "This commerce journal accepts real-money postings only."
        }
        require(amount.currency == WalletCurrency.NGN) {
            "NeaRer commerce postings are NGN-only for now."
        }
    }

    fun toLedgerEntry(reference: String): WalletLedgerEntry =
        WalletLedgerEntry(
            accountId = account.accountId,
            direction = direction,
            amount = amount,
            reference = reference,
            valueClass = account.valueClass
        )
}

object WalletCommerceJournalFactory {
    /**
     * A deposit increases the customer's wallet liability and the funds held
     * in the provider/settlement clearing account. It is not platform revenue.
     */
    fun deposit(
        journalId: String,
        providerClearingAccount: WalletCommerceAccount,
        customerWalletAccount: WalletCommerceAccount,
        amount: WalletMoney
    ): WalletJournal {
        require(providerClearingAccount.role == WalletCommerceAccountRole.PROVIDER_CLEARING_ASSET)
        require(customerWalletAccount.role == WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY)
        require(providerClearingAccount.accountId != customerWalletAccount.accountId) {
            "Provider clearing and customer wallet must be separate ledger accounts."
        }
        requireNotNull(customerWalletAccount.ownerId) {
            "A deposit must credit an identified customer wallet."
        }
        require(providerClearingAccount.valueClass == customerWalletAccount.valueClass)
        return balanced(
            journalId,
            listOf(
                WalletCommercePosting(providerClearingAccount, WalletEntryDirection.DEBIT, amount),
                WalletCommercePosting(customerWalletAccount, WalletEntryDirection.CREDIT, amount)
            )
        )
    }

    /**
     * An internal transfer debits the sender's wallet liability and credits
     * the recipient. An optional disclosed fee is credited separately to the
     * platform revenue account. No external gateway is involved in this journal.
     */
    fun internalTransfer(
        journalId: String,
        senderWallet: WalletCommerceAccount,
        recipientWallet: WalletCommerceAccount,
        platformRevenueAccount: WalletCommerceAccount?,
        amount: WalletMoney,
        fee: WalletMoney = WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN)
    ): WalletJournal {
        require(senderWallet.role == WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY)
        require(recipientWallet.role == WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY)
        require(senderWallet.accountId != recipientWallet.accountId) {
            "Sender and recipient must be different wallet accounts."
        }
        val senderOwner = requireNotNull(senderWallet.ownerId) {
            "The sender wallet must belong to a verified customer."
        }
        val recipientOwner = requireNotNull(recipientWallet.ownerId) {
            "The recipient wallet must belong to a verified customer."
        }
        require(!senderOwner.equals(recipientOwner, ignoreCase = true)) {
            "A customer cannot transfer money between their own wallet accounts."
        }
        require(senderWallet.valueClass == recipientWallet.valueClass)
        require(amount.currency == fee.currency && fee.minorUnits >= 0L)
        val total = amount.plus(fee)
        val postings = mutableListOf(
            WalletCommercePosting(senderWallet, WalletEntryDirection.DEBIT, total),
            WalletCommercePosting(recipientWallet, WalletEntryDirection.CREDIT, amount)
        )
        if (fee.isPositive()) {
            requireNotNull(platformRevenueAccount) { "A fee requires a platform revenue account." }
            require(platformRevenueAccount.role == WalletCommerceAccountRole.PLATFORM_REVENUE)
            postings += WalletCommercePosting(platformRevenueAccount, WalletEntryDirection.CREDIT, fee)
        }
        return balanced(journalId, postings)
    }

    /**
     * Splits a paid order into seller/publisher proceeds and NeaRer revenue.
     * Allocations must add up exactly to the customer debit; no rounding residue
     * or unallocated customer funds are permitted.
     */
    fun purchase(
        journalId: String,
        customerWallet: WalletCommerceAccount,
        platformRevenueAccount: WalletCommerceAccount,
        allocations: List<Pair<WalletCommerceAccount, WalletMoney>>,
        total: WalletMoney
    ): WalletJournal {
        require(customerWallet.role == WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY)
        requireNotNull(customerWallet.ownerId) {
            "A purchase debit must come from an identified customer wallet."
        }
        require(platformRevenueAccount.role == WalletCommerceAccountRole.PLATFORM_REVENUE)
        require(platformRevenueAccount.ownerId == null) {
            "The platform revenue account must not belong to an individual customer."
        }
        require(customerWallet.accountId != platformRevenueAccount.accountId) {
            "Customer and platform accounts must be separate ledger accounts."
        }
        require(allocations.isNotEmpty()) { "A purchase needs at least one proceeds allocation." }
        require(allocations.none { it.first.accountId == customerWallet.accountId })
        require(allocations.none { it.first.role == WalletCommerceAccountRole.CUSTOMER_WALLET_LIABILITY })
        require(allocations.all {
            when (it.first.role) {
                WalletCommerceAccountRole.SELLER_PAYABLE,
                WalletCommerceAccountRole.PUBLISHER_PAYABLE -> it.first.ownerId != null
                WalletCommerceAccountRole.PLATFORM_REVENUE -> it.first.ownerId == null
                else -> false
            }
        }) {
            "Seller and publisher proceeds need an identified owner; platform proceeds use the platform account."
        }
        require(allocations.count { it.first.accountId == platformRevenueAccount.accountId } == 1) {
            "The platform revenue allocation must appear exactly once."
        }
        require(allocations.single { it.first.accountId == platformRevenueAccount.accountId }.first == platformRevenueAccount) {
            "The platform revenue allocation must use the designated platform account."
        }
        require(allocations.map { it.first.accountId }.distinct().size == allocations.size) {
            "Each purchase proceeds account can appear only once."
        }
        val allocated = allocations.fold(0L) { sum, item ->
            require(item.second.isPositive()) { "Every proceeds allocation must be positive." }
            require(item.second.currency == total.currency) { "Purchase allocation currency mismatch." }
            Math.addExact(sum, item.second.minorUnits)
        }
        require(allocated == total.minorUnits) {
            "Seller, rights-holder and platform allocations must equal the exact purchase amount."
        }
        val postings = mutableListOf(
            WalletCommercePosting(customerWallet, WalletEntryDirection.DEBIT, total)
        )
        allocations.forEach { (account, money) ->
            postings += WalletCommercePosting(account, WalletEntryDirection.CREDIT, money)
        }
        return balanced(journalId, postings)
    }

    private fun balanced(journalId: String, postings: List<WalletCommercePosting>): WalletJournal {
        val journal = WalletJournal(
            journalId = journalId,
            entries = postings.map { it.toLedgerEntry(journalId) }
        )
        journal.requireBalanced()
        return journal
    }
}

/**
 * Revenue classification for the Creator Earnings view. Deposits and internal
 * transfers are explicitly excluded: they remain customer funds, not income.
 */
enum class WalletCreatorEarningLineType {
    PLATFORM_SALE_REVENUE,
    REFUND_OR_REVERSAL,
    PAYMENT_PROCESSING_FEE,
    TAX_OR_STATUTORY_DEDUCTION,
    THIRD_PARTY_CONTENT_OR_SELLER_SHARE,
    CUSTOMER_DEPOSIT_EXCLUDED,
    INTERNAL_TRANSFER_EXCLUDED
}

data class WalletCreatorEarningLine(
    val reference: String,
    val type: WalletCreatorEarningLineType,
    val amount: WalletMoney,
    val department: WalletDepartment? = null
) {
    init {
        require(reference.isNotBlank()) { "Earnings line reference is required." }
        require(amount.isPositive()) { "Earnings line amount must be positive." }
        require(amount.currency == WalletCurrency.NGN) { "Creator earnings are NGN-only for now." }
    }
}

data class WalletCreatorEarningsStatement(
    val periodId: String,
    val lines: List<WalletCreatorEarningLine>
) {
    init {
        require(periodId.isNotBlank()) { "Earnings period is required." }
        require(lines.map { it.reference }.distinct().size == lines.size) {
            "Earnings statement references must be unique; duplicate lines could pay twice."
        }
        require(lines.map { it.amount.currency }.distinct().size <= 1) {
            "A statement cannot mix currencies."
        }
    }

    /** Signed kobo: sale revenue adds; refunds, fees, tax and third-party shares subtract. */
    fun netCreatorEarnings(): WalletMoney {
        val currency = lines.firstOrNull()?.amount?.currency ?: WalletCurrency.NGN
        val net = lines.fold(0L) { sum, line ->
            val delta = when (line.type) {
                WalletCreatorEarningLineType.PLATFORM_SALE_REVENUE -> line.amount.minorUnits
                WalletCreatorEarningLineType.REFUND_OR_REVERSAL,
                WalletCreatorEarningLineType.PAYMENT_PROCESSING_FEE,
                WalletCreatorEarningLineType.TAX_OR_STATUTORY_DEDUCTION,
                WalletCreatorEarningLineType.THIRD_PARTY_CONTENT_OR_SELLER_SHARE ->
                    Math.negateExact(line.amount.minorUnits)
                WalletCreatorEarningLineType.CUSTOMER_DEPOSIT_EXCLUDED,
                WalletCreatorEarningLineType.INTERNAL_TRANSFER_EXCLUDED -> 0L
            }
            Math.addExact(sum, delta)
        }
        return WalletMoney.ofMinorUnits(net, currency)
    }

    fun excludedCustomerFundTotal(): WalletMoney {
        val excluded = lines.filter {
            it.type == WalletCreatorEarningLineType.CUSTOMER_DEPOSIT_EXCLUDED ||
                it.type == WalletCreatorEarningLineType.INTERNAL_TRANSFER_EXCLUDED
        }
        val total = excluded.fold(0L) { sum, line -> Math.addExact(sum, line.amount.minorUnits) }
        return WalletMoney.ofMinorUnits(total, lines.firstOrNull()?.amount?.currency ?: WalletCurrency.NGN)
    }
}
