package com.nearer.app

/**
 * Immutable client-side intent for a proposed NeaRer-to-NeaRer transfer.
 * This is NOT a posted transfer, balance, recipient lookup, or proof of ownership.
 * Real transfers must be authenticated, checked and posted atomically by the
 * authorised Wallet service. A public NeaRer ID is never an authentication factor.
 */
data class WalletInternalTransferIntent(
    val transferId: String,
    val senderNeaRerId: String,
    val recipientNeaRerId: String,
    val amount: WalletMoney,
    val fee: WalletMoney,
    val note: String? = null
) {
    init {
        require(transferId.isNotBlank()) { "Transfer reference is required." }
        val normalizedSenderId = NeaRerIdentity.normalize(senderNeaRerId)
            ?: throw IllegalArgumentException("Your NeaRer ID is not valid.")
        val normalizedRecipientId = NeaRerIdentity.normalize(recipientNeaRerId)
            ?: throw IllegalArgumentException("Enter a valid recipient NeaRer ID.")
        require(!normalizedSenderId.equals(normalizedRecipientId, ignoreCase = true)) {
            "Choose another NeaRer account. You cannot send money to the same wallet."
        }
        require(recipientNeaRerId.length <= MAX_RECIPIENT_ID_LENGTH) { "That NeaRer ID is too long." }
        require(amount.currency == WalletCurrency.NGN) { "NeaRer transfers are NGN-only for now." }
        require(amount.isPositive()) { "Enter an amount greater than zero." }
        require(fee.currency == amount.currency) { "Transfer fee currency must match the amount." }
        require(fee.minorUnits >= 0L) { "Transfer fee cannot be negative." }
        require(note == null || note.length <= MAX_NOTE_LENGTH) { "Transfer note is too long." }
        amount.plus(fee) // Reject kobo overflow before a transfer can be reviewed.
    }

    fun totalDebit(): WalletMoney = amount.plus(fee)

    companion object {
        const val MAX_RECIPIENT_ID_LENGTH = 64
        const val MAX_NOTE_LENGTH = 120
    }
}

/** Local presentation states only; no client-side success or settlement state. */
enum class WalletInternalTransferDraftState {
    DRAFT,
    REQUIRES_REVIEW,
    READY_FOR_ONLINE_SUBMISSION,
    NOT_SENT_OFFLINE,
    CANCELLED,
    EXPIRED
}
