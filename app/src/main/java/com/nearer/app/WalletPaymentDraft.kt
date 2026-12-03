package com.nearer.app

/**
 * Immutable terms for a user-authored payment draft. These values are a local
 * request only; they are not a reservation, debit, transfer or proof of funds.
 */
data class WalletDraftTerms(
    val recipientReference: String,
    val amount: WalletMoney,
    val fee: WalletMoney
) {
    init {
        require(recipientReference.matches(Regex("[A-Za-z0-9][A-Za-z0-9._:-]{0,127}"))) {
            "Recipient must be an opaque reference token, not raw account details."
        }
        require(amount.isPositive()) { "Payment amount must be positive." }
        require(fee.minorUnits >= 0L) { "Payment fee cannot be negative." }
        require(amount.currency == fee.currency) { "Amount and fee currencies must match." }
        // Validate total now so an overflow cannot appear later during confirmation.
        amount.plus(fee)
    }
}

data class WalletPaymentDraft(
    val draftId: String,
    val ownerId: String,
    val terms: WalletDraftTerms,
    val createdAtEpochMillis: Long,
    val expiresAtEpochMillis: Long,
    val reviewedTerms: WalletDraftTerms? = null,
    val reviewedAtEpochMillis: Long? = null
) {
    init {
        require(draftId.isNotBlank()) { "Draft ID is required." }
        require(ownerId.isNotBlank()) { "Draft owner is required." }
        require(createdAtEpochMillis >= 0L) { "Draft creation time is invalid." }
        require(expiresAtEpochMillis > createdAtEpochMillis) { "Draft expiry must follow creation." }
        require((reviewedTerms == null) == (reviewedAtEpochMillis == null)) {
            "Reviewed terms and review time must be stored together."
        }
        reviewedAtEpochMillis?.let {
            require(it >= createdAtEpochMillis && it < expiresAtEpochMillis) {
                "Review time must fall within the draft lifetime."
            }
        }
    }

    /**
     * Records a fresh, explicit review while online. A review never submits the
     * payment; it only binds the user's confirmation to the exact current terms.
     */
    fun reviewCurrentTerms(nowEpochMillis: Long, isOnline: Boolean): WalletPaymentDraft {
        require(isOnline) { "A payment draft can only be reviewed for submission while online." }
        require(nowEpochMillis >= createdAtEpochMillis && nowEpochMillis < expiresAtEpochMillis) {
            "Expired or not-yet-valid drafts cannot be reviewed."
        }
        return copy(terms = terms, reviewedTerms = terms, reviewedAtEpochMillis = nowEpochMillis)
    }

    fun evaluate(
        currentTerms: WalletDraftTerms,
        nowEpochMillis: Long,
        isOnline: Boolean
    ): WalletDraftDecision {
        if (nowEpochMillis >= expiresAtEpochMillis) return WalletDraftDecision.EXPIRED
        if (nowEpochMillis < createdAtEpochMillis) return WalletDraftDecision.REVIEW_REQUIRED
        if (!isOnline) return WalletDraftDecision.OFFLINE_NOT_SENT
        if (reviewedTerms == null || reviewedAtEpochMillis == null) {
            return WalletDraftDecision.REVIEW_REQUIRED
        }
        if (currentTerms != terms || reviewedTerms != currentTerms) {
            return WalletDraftDecision.REVIEW_REQUIRED
        }
        if (reviewedAtEpochMillis >= expiresAtEpochMillis || reviewedAtEpochMillis > nowEpochMillis) {
            return WalletDraftDecision.REVIEW_REQUIRED
        }
        return WalletDraftDecision.READY_FOR_EXPLICIT_SUBMISSION
    }
}

enum class WalletDraftDecision {
    /** The draft is local only and must not be transmitted. */
    OFFLINE_NOT_SENT,
    /** User must inspect and confirm the exact recipient, amount, fee and currency. */
    REVIEW_REQUIRED,
    /** UI may offer a separate submit action; this decision does not submit anything. */
    READY_FOR_EXPLICIT_SUBMISSION,
    /** Draft must be abandoned and recreated. */
    EXPIRED
}
