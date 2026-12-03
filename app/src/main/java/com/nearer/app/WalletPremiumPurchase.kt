package com.nearer.app

/**
 * Product catalogue contract for NeaRer's optional paid features.
 *
 * This is a client-side description/validation model only. It cannot debit a
 * wallet, prove payment, grant entitlement, calculate creator earnings or
 * override a server-issued entitlement. The authorised Wallet service must
 * revalidate every field against its own catalogue before charging.
 */
enum class WalletPurchaseDuration {
    ONE_TIME,
    MONTHLY
}

data class WalletPremiumOffer(
    val productId: String,
    val department: WalletDepartment,
    val title: String,
    val description: String,
    val price: WalletMoney,
    val duration: WalletPurchaseDuration
) {
    init {
        require(productId.matches(PRODUCT_ID_PATTERN)) { "Premium feature ID is invalid." }
        require(title.isNotBlank() && title.length <= MAX_TITLE_LENGTH) {
            "Enter a short feature name."
        }
        require(description.length <= MAX_DESCRIPTION_LENGTH) {
            "Feature description is too long."
        }
        require(price.currency == WalletCurrency.NGN) {
            "NeaRer premium purchases are NGN-only for now."
        }
        require(price.isPositive()) { "A paid feature must have a price greater than zero." }
    }

    companion object {
        private val PRODUCT_ID_PATTERN = Regex("[a-z0-9][a-z0-9._-]{2,79}")
        const val MAX_TITLE_LENGTH = 80
        const val MAX_DESCRIPTION_LENGTH = 240
    }
}

/**
 * Purchase lifecycle shown to the app. Only the trusted Wallet service may
 * transition a purchase to PAID or issue an entitlement after an atomic debit.
 */
enum class WalletPremiumPurchaseState {
    DRAFT,
    REQUIRES_CONFIRMATION,
    SUBMITTED,
    PENDING,
    PAID,
    FAILED,
    REFUNDED,
    REVIEW_REQUIRED,
    EXPIRED,
    CANCELLED
}

/**
 * A request to buy an offer. It deliberately has no local "complete" method:
 * successful payment and entitlement issuance belong to the trusted service.
 */
data class WalletPremiumPurchaseRequest(
    val purchaseId: String,
    val ownerId: String,
    val offer: WalletPremiumOffer,
    val idempotencyKey: String
) {
    init {
        require(purchaseId.isNotBlank()) { "Purchase reference is required." }
        require(ownerId.isNotBlank()) { "Wallet owner is required." }
        require(idempotencyKey.matches(Regex("[A-Za-z0-9._:-]{16,128}"))) {
            "A stable purchase idempotency key is required."
        }
    }
}

/**
 * Read-only entitlement projection returned by the trusted service.
 * A null expiry means lifetime access; a timestamp means access ends at that
 * instant. This data class is not a cryptographic proof and must not be minted
 * by the Android client.
 */
data class WalletPremiumEntitlement(
    val ownerId: String,
    val productId: String,
    val purchaseId: String,
    val grantedAtEpochMillis: Long,
    val expiresAtEpochMillis: Long?
) {
    init {
        require(ownerId.isNotBlank()) { "Entitlement owner is required." }
        require(productId.isNotBlank()) { "Entitlement product is required." }
        require(purchaseId.isNotBlank()) { "Entitlement purchase reference is required." }
        require(grantedAtEpochMillis >= 0L) { "Entitlement grant time is invalid." }
        require(expiresAtEpochMillis == null || expiresAtEpochMillis > grantedAtEpochMillis) {
            "Entitlement expiry must be after its grant time."
        }
    }

    fun isActiveAt(nowEpochMillis: Long): Boolean =
        nowEpochMillis >= grantedAtEpochMillis &&
            (expiresAtEpochMillis == null || nowEpochMillis < expiresAtEpochMillis)
}
