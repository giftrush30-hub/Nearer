package com.nearer.app

/**
 * Shared payment request contract for NeaRer departments.
 *
 * A department can describe what the user is buying, but cannot debit a Wallet
 * or set a balance. Only the authorised Wallet service may validate and settle
 * this request. The order reference must be stable and unique within its department.
 */
enum class WalletDepartment {
    MESSAGING,
    SHARE,
    STUDIO,
    LIBRARY,
    MOVIES,
    BUSINESS_CENTER,
    COMMUNITY,
    GAMES,
    ACADEMY,
    OTHER
}

data class WalletDepartmentPurchaseIntent(
    val purchaseId: String,
    val department: WalletDepartment,
    val orderReference: String,
    val itemTitle: String,
    val amount: WalletMoney,
    val valueClass: WalletValueClass = WalletValueClass.REAL_MONEY
) {
    init {
        require(purchaseId.isNotBlank()) { "Purchase reference is required." }
        require(orderReference.isNotBlank()) { "Department order reference is required." }
        require(orderReference.length <= MAX_REFERENCE_LENGTH) { "Department order reference is too long." }
        require(itemTitle.isNotBlank()) { "Purchase description is required." }
        require(itemTitle.length <= MAX_TITLE_LENGTH) { "Purchase description is too long." }
        require(amount.currency == WalletCurrency.NGN) { "Department checkout is NGN-only for now." }
        require(amount.isPositive()) { "Purchase amount must be greater than zero." }
        require(valueClass == WalletValueClass.REAL_MONEY) {
            "Department checkout cannot silently convert points or rewards into money."
        }
    }

    companion object {
        const val MAX_REFERENCE_LENGTH = 128
        const val MAX_TITLE_LENGTH = 80
    }
}
