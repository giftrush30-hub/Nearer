package com.nearer.app

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/**
 * Currency-safe money primitives for NeaRer Wallet.
 *
 * Amounts are represented in integer minor units (for NGN, one naira = 100 kobo).
 * This module is deliberately provider- and Android-independent. It does not hold
 * balances, submit payments, or make an offline transaction authoritative.
 */
data class WalletCurrency(
    val code: String,
    val minorUnitScale: Int
) {
    init {
        require(code.matches(Regex("[A-Z]{3}"))) { "Currency must be a three-letter uppercase code." }
        require(minorUnitScale in 0..4) { "Unsupported currency precision." }
    }

    companion object {
        val NGN = WalletCurrency("NGN", 2)
        val USD = WalletCurrency("USD", 2)
        val GBP = WalletCurrency("GBP", 2)
        val EUR = WalletCurrency("EUR", 2)
    }
}

data class WalletMoney private constructor(
    val minorUnits: Long,
    val currency: WalletCurrency
) {
    fun plus(other: WalletMoney): WalletMoney {
        requireSameCurrency(other)
        return ofMinorUnits(Math.addExact(minorUnits, other.minorUnits), currency)
    }

    fun minus(other: WalletMoney): WalletMoney {
        requireSameCurrency(other)
        return ofMinorUnits(Math.subtractExact(minorUnits, other.minorUnits), currency)
    }

    fun isPositive(): Boolean = minorUnits > 0L
    fun isZero(): Boolean = minorUnits == 0L

    fun toDecimalString(): String {
        val sign = if (minorUnits < 0L) "-" else ""
        val absolute = BigInteger.valueOf(minorUnits).abs()
        if (currency.minorUnitScale == 0) return sign + absolute.toString()
        val divisor = BigInteger.TEN.pow(currency.minorUnitScale)
        val parts = absolute.divideAndRemainder(divisor)
        return sign + parts[0].toString() + "." +
            parts[1].toString().padStart(currency.minorUnitScale, '0')
    }

    private fun requireSameCurrency(other: WalletMoney) {
        require(currency == other.currency) { "Currency mismatch: ${currency.code} and ${other.currency.code}." }
    }

    companion object {
        fun ofMinorUnits(minorUnits: Long, currency: WalletCurrency): WalletMoney =
            WalletMoney(minorUnits, currency)

        /**
         * Parses a human-entered decimal without floating-point conversion or rounding.
         * Excess fractional digits and values outside Long minor-unit range are rejected.
         */
        fun parseDecimal(value: String, currency: WalletCurrency): WalletMoney {
            val normalized = value.trim()
            require(normalized.isNotEmpty()) { "Amount is required." }
            require(DECIMAL_PATTERN.matches(normalized)) { "Enter a valid non-negative decimal amount." }
            val decimal = try {
                BigDecimal(normalized)
            } catch (error: NumberFormatException) {
                throw IllegalArgumentException("Enter a valid decimal amount.", error)
            }
            val scaled = try {
                decimal.setScale(currency.minorUnitScale, RoundingMode.UNNECESSARY)
                    .movePointRight(currency.minorUnitScale)
                    .longValueExact()
            } catch (error: ArithmeticException) {
                throw IllegalArgumentException("Amount has too many decimal places or is too large.", error)
            }
            return WalletMoney(scaled, currency)
        }

        private val DECIMAL_PATTERN = Regex("(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?")
    }
}

enum class WalletEntryDirection { DEBIT, CREDIT }

data class WalletLedgerEntry(
    val accountId: String,
    val direction: WalletEntryDirection,
    val amount: WalletMoney,
    val reference: String? = null,
    /** Every posting belongs to exactly one non-interchangeable Wallet value class. */
    val valueClass: WalletValueClass = WalletValueClass.REAL_MONEY
) {
    init {
        require(accountId.isNotBlank()) { "Ledger account ID is required." }
        require(amount.isPositive()) { "Ledger entries must have a positive amount." }
        require(reference == null || reference.isNotBlank()) { "Entry reference cannot be blank." }
    }
}

data class WalletJournal(
    val journalId: String,
    val entries: List<WalletLedgerEntry>
) {
    init {
        require(journalId.isNotBlank()) { "Journal ID is required." }
        require(entries.size >= 2) { "A journal must contain at least two entries." }
    }

    /**
     * A journal balances independently for every currency AND value class.
     * Real money can never be used to balance loyalty points, game rewards,
     * promotional credit or department credit. Cross-currency netting is also
     * prohibited; FX requires separately balanced currency legs and an explicit
     * FX/clearing account within the same value class.
     */
    fun validateBalanced(): Boolean {
        val totals = entries.groupBy { it.amount.currency to it.valueClass }.mapValues { (_, classEntries) ->
            classEntries.fold(BigInteger.ZERO) { total, entry ->
                val value = BigInteger.valueOf(entry.amount.minorUnits)
                total + if (entry.direction == WalletEntryDirection.DEBIT) value else value.negate()
            }
        }
        return totals.isNotEmpty() && totals.values.all { it == BigInteger.ZERO }
    }

    fun requireBalanced() {
        require(validateBalanced()) { "Journal must balance debits and credits separately for each currency and Wallet value class." }
    }
}

enum class WalletPaymentState {
    DRAFT,
    REQUIRES_USER_CONFIRMATION,
    READY_TO_SUBMIT,
    SUBMITTED,
    PENDING_PROVIDER,
    SUCCEEDED,
    FAILED,
    REVIEW_REQUIRED,
    EXPIRED,
    CANCELLED,
    REVERSED,
    REFUNDED
}

enum class WalletPaymentEvent {
    REQUEST_CONFIRMATION,
    CONFIRM,
    SUBMIT,
    PROVIDER_PENDING,
    PROVIDER_SUCCEEDED,
    PROVIDER_FAILED,
    FLAG_FOR_REVIEW,
    EXPIRE,
    CANCEL,
    REVERSE,
    REFUND,
    RESOLVE_AS_PENDING,
    RESOLVE_AS_SUCCEEDED,
    RESOLVE_AS_FAILED
}

/**
 * Pure state-transition policy, not a security boundary.
 *
 * authoritativeConfirmation is a caller assertion used to test/guard legal
 * transitions. Any Android caller can construct that boolean, so production
 * authority must come from an authenticated server-side provider event and
 * reconciliation result. Never treat this client-side flag as proof of payment.
 */
object WalletPaymentStateMachine {
    fun transition(
        current: WalletPaymentState,
        event: WalletPaymentEvent,
        authoritativeConfirmation: Boolean = false
    ): WalletPaymentState {
        val next = when (current to event) {
            WalletPaymentState.DRAFT to WalletPaymentEvent.REQUEST_CONFIRMATION ->
                WalletPaymentState.REQUIRES_USER_CONFIRMATION
            WalletPaymentState.REQUIRES_USER_CONFIRMATION to WalletPaymentEvent.CONFIRM ->
                WalletPaymentState.READY_TO_SUBMIT
            WalletPaymentState.READY_TO_SUBMIT to WalletPaymentEvent.SUBMIT ->
                WalletPaymentState.SUBMITTED
            WalletPaymentState.SUBMITTED to WalletPaymentEvent.PROVIDER_PENDING ->
                WalletPaymentState.PENDING_PROVIDER
            WalletPaymentState.SUBMITTED to WalletPaymentEvent.PROVIDER_SUCCEEDED ->
                WalletPaymentState.SUCCEEDED
            WalletPaymentState.PENDING_PROVIDER to WalletPaymentEvent.PROVIDER_SUCCEEDED ->
                WalletPaymentState.SUCCEEDED
            WalletPaymentState.SUBMITTED to WalletPaymentEvent.PROVIDER_FAILED ->
                WalletPaymentState.FAILED
            WalletPaymentState.PENDING_PROVIDER to WalletPaymentEvent.PROVIDER_FAILED ->
                WalletPaymentState.FAILED
            WalletPaymentState.SUBMITTED to WalletPaymentEvent.FLAG_FOR_REVIEW ->
                WalletPaymentState.REVIEW_REQUIRED
            WalletPaymentState.PENDING_PROVIDER to WalletPaymentEvent.FLAG_FOR_REVIEW ->
                WalletPaymentState.REVIEW_REQUIRED
            WalletPaymentState.REVIEW_REQUIRED to WalletPaymentEvent.RESOLVE_AS_PENDING ->
                WalletPaymentState.PENDING_PROVIDER
            WalletPaymentState.REVIEW_REQUIRED to WalletPaymentEvent.RESOLVE_AS_SUCCEEDED ->
                WalletPaymentState.SUCCEEDED
            WalletPaymentState.REVIEW_REQUIRED to WalletPaymentEvent.RESOLVE_AS_FAILED ->
                WalletPaymentState.FAILED
            WalletPaymentState.DRAFT to WalletPaymentEvent.EXPIRE,
            WalletPaymentState.REQUIRES_USER_CONFIRMATION to WalletPaymentEvent.EXPIRE,
            WalletPaymentState.READY_TO_SUBMIT to WalletPaymentEvent.EXPIRE ->
                WalletPaymentState.EXPIRED
            WalletPaymentState.DRAFT to WalletPaymentEvent.CANCEL,
            WalletPaymentState.REQUIRES_USER_CONFIRMATION to WalletPaymentEvent.CANCEL,
            WalletPaymentState.READY_TO_SUBMIT to WalletPaymentEvent.CANCEL ->
                WalletPaymentState.CANCELLED
            WalletPaymentState.SUCCEEDED to WalletPaymentEvent.REVERSE ->
                WalletPaymentState.REVERSED
            WalletPaymentState.SUCCEEDED to WalletPaymentEvent.REFUND ->
                WalletPaymentState.REFUNDED
            else -> throw IllegalStateException("Illegal Wallet payment transition: $current -> $event.")
        }

        if (next in setOf(
                WalletPaymentState.PENDING_PROVIDER,
                WalletPaymentState.SUCCEEDED,
                WalletPaymentState.FAILED,
                WalletPaymentState.REVERSED,
                WalletPaymentState.REFUNDED
            )
        ) {
            require(authoritativeConfirmation) {
                "Provider-dependent payment states require authoritative provider/operator confirmation."
            }
        }
        return next
    }
}

/**
 * Stable operation identity used to deduplicate retries. Callers must persist and
 * reuse the same key for the same user-intended operation; never generate a new key
 * merely because a network request timed out.
 */
data class WalletIdempotencyIdentity(
    val ownerId: String,
    val operationId: String,
    val key: String
) {
    init {
        require(ownerId.isNotBlank()) { "Owner ID is required." }
        require(operationId.isNotBlank()) { "Operation ID is required." }
        require(key.matches(Regex("[A-Za-z0-9._:-]{16,128}"))) {
            "Idempotency key must be 16–128 safe characters."
        }
    }
}
