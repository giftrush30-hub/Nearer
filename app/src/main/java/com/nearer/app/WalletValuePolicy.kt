package com.nearer.app

/**
 * Value classes in NeaRer Wallet are intentionally not interchangeable.
 *
 * These are policy labels, not spendable balances or proof that a reward program
 * has been approved. A future ledger must persist the value class on every entry
 * and enforce this policy on the trusted service as well as in the client.
 */
enum class WalletValueClass {
    REAL_MONEY,
    PROMOTIONAL_CREDIT,
    LOYALTY_POINTS,
    GAME_REWARD,
    DEPARTMENT_CREDIT
}

enum class WalletValueAction {
    RECEIVE,
    PURCHASE_GOODS_OR_SERVICES,
    TRANSFER_TO_ANOTHER_USER,
    WITHDRAW_TO_BANK,
    CONVERT_TO_REAL_MONEY,
    PAY_FOR_PROMOTION_OR_VISIBILITY,
    PAY_FOR_DEPARTMENT_FEATURE,
    ENTER_GAME
}

/**
 * Conservative default policy for the first Wallet foundation.
 *
 * It deliberately grants no cash-equivalence to points or credits. Any future
 * expansion must be an explicit product/legal decision, not an implicit cast
 * between numeric balances.
 */
object WalletValuePolicy {
    fun isAllowed(
        valueClass: WalletValueClass,
        action: WalletValueAction,
        departmentId: String? = null
    ): Boolean = when (valueClass) {
        WalletValueClass.REAL_MONEY -> when (action) {
            WalletValueAction.RECEIVE,
            WalletValueAction.PURCHASE_GOODS_OR_SERVICES,
            WalletValueAction.TRANSFER_TO_ANOTHER_USER,
            WalletValueAction.WITHDRAW_TO_BANK,
            WalletValueAction.PAY_FOR_DEPARTMENT_FEATURE,
            WalletValueAction.PAY_FOR_PROMOTION_OR_VISIBILITY -> true
            WalletValueAction.CONVERT_TO_REAL_MONEY,
            WalletValueAction.ENTER_GAME -> false
        }

        WalletValueClass.PROMOTIONAL_CREDIT -> when (action) {
            WalletValueAction.RECEIVE,
            WalletValueAction.PURCHASE_GOODS_OR_SERVICES,
            WalletValueAction.PAY_FOR_DEPARTMENT_FEATURE -> true
            WalletValueAction.TRANSFER_TO_ANOTHER_USER,
            WalletValueAction.WITHDRAW_TO_BANK,
            WalletValueAction.CONVERT_TO_REAL_MONEY,
            WalletValueAction.PAY_FOR_PROMOTION_OR_VISIBILITY,
            WalletValueAction.ENTER_GAME -> false
        }

        WalletValueClass.LOYALTY_POINTS -> when (action) {
            WalletValueAction.RECEIVE,
            WalletValueAction.PURCHASE_GOODS_OR_SERVICES,
            WalletValueAction.PAY_FOR_DEPARTMENT_FEATURE -> true
            WalletValueAction.TRANSFER_TO_ANOTHER_USER,
            WalletValueAction.WITHDRAW_TO_BANK,
            WalletValueAction.CONVERT_TO_REAL_MONEY,
            WalletValueAction.PAY_FOR_PROMOTION_OR_VISIBILITY,
            WalletValueAction.ENTER_GAME -> false
        }

        WalletValueClass.GAME_REWARD -> when (action) {
            WalletValueAction.RECEIVE,
            WalletValueAction.PURCHASE_GOODS_OR_SERVICES -> true
            WalletValueAction.TRANSFER_TO_ANOTHER_USER,
            WalletValueAction.WITHDRAW_TO_BANK,
            WalletValueAction.CONVERT_TO_REAL_MONEY,
            WalletValueAction.PAY_FOR_PROMOTION_OR_VISIBILITY,
            WalletValueAction.PAY_FOR_DEPARTMENT_FEATURE,
            WalletValueAction.ENTER_GAME -> false
        }

        WalletValueClass.DEPARTMENT_CREDIT -> when (action) {
            WalletValueAction.RECEIVE,
            WalletValueAction.PAY_FOR_DEPARTMENT_FEATURE -> !departmentId.isNullOrBlank()
            WalletValueAction.PURCHASE_GOODS_OR_SERVICES -> !departmentId.isNullOrBlank()
            WalletValueAction.TRANSFER_TO_ANOTHER_USER,
            WalletValueAction.WITHDRAW_TO_BANK,
            WalletValueAction.CONVERT_TO_REAL_MONEY,
            WalletValueAction.PAY_FOR_PROMOTION_OR_VISIBILITY,
            WalletValueAction.ENTER_GAME -> false
        }
    }

    /** Numeric values from different classes must never be added or compared as one balance. */
    fun requireSameValueClass(left: WalletValueClass, right: WalletValueClass) {
        require(left == right) {
            "Wallet value classes cannot be mixed: $left and $right."
        }
    }
}
