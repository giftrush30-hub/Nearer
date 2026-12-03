package com.nearer.app

/**
 * A user-authored request for another NeaRer member to pay them.
 *
 * A request is not a payment, debit, credit, reservation of funds, proof of identity,
 * or proof that money was received. Preparing a share payload does not transmit it.
 * The receiving client must display it as a request and must never auto-pay it.
 */
data class WalletPaymentRequestTerms(
    val requesterPublicId: String,
    val targetPublicId: String? = null,
    val amount: WalletMoney? = null,
    val currency: WalletCurrency = WalletCurrency.NGN,
    val note: String = ""
) {
    init {
        require(NeaRerIdentity.normalize(requesterPublicId) != null) {
            "A valid NeaRer requester ID is required."
        }
        require(targetPublicId == null || NeaRerIdentity.normalize(targetPublicId) != null) {
            "Target NeaRer ID is invalid."
        }
        require(targetPublicId == null || NeaRerIdentity.normalize(targetPublicId) != NeaRerIdentity.normalize(requesterPublicId)) {
            "You cannot request money from your own NeaRer ID."
        }
        require(amount == null || amount.isPositive()) {
            "A fixed request amount must be positive."
        }
        require(amount == null || amount.currency == currency) {
            "Request amount and request currency must match."
        }
        require(note.length <= MAX_NOTE_LENGTH) { "Request note is too long." }
        require(note.none { it.isISOControl() }) { "Request note contains unsupported control characters." }
    }

    companion object {
        const val MAX_NOTE_LENGTH = 160
    }
}

enum class WalletPaymentRequestState {
    DRAFT,
    READY_TO_SHARE,
    EXPIRED,
    CANCELLED
}

enum class WalletPaymentRequestDecision {
    EDIT_OR_REVIEW,
    READY_FOR_USER_INITIATED_SHARE,
    EXPIRED,
    CANCELLED
}

data class WalletPaymentRequestDraft(
    val requestId: String,
    /** Local storage partition only; never exported in the share payload. */
    val ownerId: String,
    val terms: WalletPaymentRequestTerms,
    val createdAtEpochMillis: Long,
    val expiresAtEpochMillis: Long,
    val state: WalletPaymentRequestState = WalletPaymentRequestState.DRAFT,
    val preparedAtEpochMillis: Long? = null
) {
    init {
        require(requestId.matches(REQUEST_ID_PATTERN)) { "Request ID is invalid." }
        require(ownerId.isNotBlank()) { "Request owner is required." }
        require(createdAtEpochMillis >= 0L) { "Request creation time is invalid." }
        require(expiresAtEpochMillis > createdAtEpochMillis) { "Request expiry must follow creation." }
        require((state == WalletPaymentRequestState.READY_TO_SHARE) == (preparedAtEpochMillis != null)) {
            "Only a prepared request may contain a share-preparation time."
        }
        preparedAtEpochMillis?.let {
            require(it >= createdAtEpochMillis && it < expiresAtEpochMillis) {
                "Share preparation must fall within the request lifetime."
            }
        }
    }

    fun prepareForSharing(nowEpochMillis: Long): WalletPaymentRequestDraft {
        require(state == WalletPaymentRequestState.DRAFT) { "Only a draft can be prepared for sharing." }
        require(nowEpochMillis >= createdAtEpochMillis && nowEpochMillis < expiresAtEpochMillis) {
            "Expired or not-yet-valid requests cannot be shared."
        }
        return copy(state = WalletPaymentRequestState.READY_TO_SHARE, preparedAtEpochMillis = nowEpochMillis)
    }

    /**
     * Creates display/transport data only. The caller must still ask the user to
     * choose a recipient and explicitly send it through Messaging or Share.
     */
    fun createSharePayload(nowEpochMillis: Long): WalletPaymentRequestSharePayload {
        require(state == WalletPaymentRequestState.READY_TO_SHARE) {
            "Review the request before preparing its share card."
        }
        require(nowEpochMillis >= createdAtEpochMillis && nowEpochMillis < expiresAtEpochMillis) {
            "Expired requests cannot be shared."
        }
        require(preparedAtEpochMillis != null && preparedAtEpochMillis <= nowEpochMillis) {
            "A request cannot be shared before its review time."
        }
        return WalletPaymentRequestSharePayload(
            requestId = requestId,
            requesterPublicId = terms.requesterPublicId,
            targetPublicId = terms.targetPublicId,
            amountMinorUnits = terms.amount?.minorUnits,
            currencyCode = terms.currency.code,
            currencyScale = terms.currency.minorUnitScale,
            note = terms.note,
            expiresAtEpochMillis = expiresAtEpochMillis
        )
    }

    fun cancel(): WalletPaymentRequestDraft {
        require(state != WalletPaymentRequestState.EXPIRED) { "An expired request cannot be cancelled." }
        require(state != WalletPaymentRequestState.CANCELLED) { "Request is already cancelled." }
        return copy(state = WalletPaymentRequestState.CANCELLED, preparedAtEpochMillis = null)
    }

    fun evaluate(nowEpochMillis: Long): WalletPaymentRequestDecision {
        if (state == WalletPaymentRequestState.CANCELLED) return WalletPaymentRequestDecision.CANCELLED
        if (nowEpochMillis >= expiresAtEpochMillis) return WalletPaymentRequestDecision.EXPIRED
        if (nowEpochMillis < createdAtEpochMillis) return WalletPaymentRequestDecision.EDIT_OR_REVIEW
        return if (
            state == WalletPaymentRequestState.READY_TO_SHARE &&
            preparedAtEpochMillis != null &&
            preparedAtEpochMillis <= nowEpochMillis
        ) {
            WalletPaymentRequestDecision.READY_FOR_USER_INITIATED_SHARE
        } else {
            WalletPaymentRequestDecision.EDIT_OR_REVIEW
        }
    }

    companion object {
        private val REQUEST_ID_PATTERN = Regex("[A-Za-z0-9][A-Za-z0-9._:-]{7,127}")
    }
}

/**
 * Safe share representation: deliberately excludes the local owner key and all
 * bank/card/account credentials. It is an unsigned request, not payment authority.
 */
data class WalletPaymentRequestSharePayload(
    val requestId: String,
    val requesterPublicId: String,
    val targetPublicId: String?,
    val amountMinorUnits: Long?,
    val currencyCode: String,
    val currencyScale: Int,
    val note: String,
    val expiresAtEpochMillis: Long
) {
    init {
        require(requestId.matches(Regex("[A-Za-z0-9][A-Za-z0-9._:-]{7,127}")))
        require(NeaRerIdentity.normalize(requesterPublicId) != null)
        require(
            targetPublicId == null ||
                (NeaRerIdentity.normalize(targetPublicId) != null &&
                    NeaRerIdentity.normalize(targetPublicId) != NeaRerIdentity.normalize(requesterPublicId))
        )
        require(amountMinorUnits == null || amountMinorUnits > 0L)
        require(currencyCode.matches(Regex("[A-Z]{3}")))
        require(currencyScale in 0..4)
        require(note.length <= WalletPaymentRequestTerms.MAX_NOTE_LENGTH)
        require(note.none { it.isISOControl() })
        require(expiresAtEpochMillis > 0L)
    }

    val kind: String get() = "NEARER_PAYMENT_REQUEST"
    val isPaymentInstruction: Boolean get() = false
    val requiresRecipientReview: Boolean get() = true
    val requiresExplicitPayerAction: Boolean get() = true
}
