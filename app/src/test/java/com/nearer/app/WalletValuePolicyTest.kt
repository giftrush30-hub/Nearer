package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class WalletValuePolicyTest {
    @Test
    fun realMoneyCanPayForOrdinaryAndPromotionPurchasesButNotEnterGames() {
        assertTrue(WalletValuePolicy.isAllowed(WalletValueClass.REAL_MONEY, WalletValueAction.PURCHASE_GOODS_OR_SERVICES))
        assertTrue(WalletValuePolicy.isAllowed(WalletValueClass.REAL_MONEY, WalletValueAction.PAY_FOR_PROMOTION_OR_VISIBILITY))
        assertTrue(WalletValuePolicy.isAllowed(WalletValueClass.REAL_MONEY, WalletValueAction.TRANSFER_TO_ANOTHER_USER))
        assertFalse(WalletValuePolicy.isAllowed(WalletValueClass.REAL_MONEY, WalletValueAction.WITHDRAW_TO_BANK))
        assertFalse(WalletValuePolicy.isAllowed(WalletValueClass.REAL_MONEY, WalletValueAction.ENTER_GAME))
    }

    @Test
    fun pointsAndRewardsCannotBecomeCashOrFundPromotion() {
        listOf(WalletValueClass.LOYALTY_POINTS, WalletValueClass.GAME_REWARD).forEach { valueClass ->
            assertFalse(WalletValuePolicy.isAllowed(valueClass, WalletValueAction.CONVERT_TO_REAL_MONEY))
            assertFalse(WalletValuePolicy.isAllowed(valueClass, WalletValueAction.WITHDRAW_TO_BANK))
            assertFalse(WalletValuePolicy.isAllowed(valueClass, WalletValueAction.PAY_FOR_PROMOTION_OR_VISIBILITY))
            assertFalse(WalletValuePolicy.isAllowed(valueClass, WalletValueAction.TRANSFER_TO_ANOTHER_USER))
        }
    }

    @Test
    fun promotionalCreditCannotBeWithdrawnTransferredOrUsedForPromotion() {
        assertTrue(WalletValuePolicy.isAllowed(WalletValueClass.PROMOTIONAL_CREDIT, WalletValueAction.PURCHASE_GOODS_OR_SERVICES))
        assertFalse(WalletValuePolicy.isAllowed(WalletValueClass.PROMOTIONAL_CREDIT, WalletValueAction.WITHDRAW_TO_BANK))
        assertFalse(WalletValuePolicy.isAllowed(WalletValueClass.PROMOTIONAL_CREDIT, WalletValueAction.TRANSFER_TO_ANOTHER_USER))
        assertFalse(WalletValuePolicy.isAllowed(WalletValueClass.PROMOTIONAL_CREDIT, WalletValueAction.PAY_FOR_PROMOTION_OR_VISIBILITY))
    }

    @Test
    fun departmentCreditRequiresDepartmentContextAndCannotMoveBetweenUsers() {
        assertTrue(WalletValuePolicy.isAllowed(
            WalletValueClass.DEPARTMENT_CREDIT,
            WalletValueAction.PAY_FOR_DEPARTMENT_FEATURE,
            departmentId = "library"
        ))
        assertFalse(WalletValuePolicy.isAllowed(
            WalletValueClass.DEPARTMENT_CREDIT,
            WalletValueAction.PAY_FOR_DEPARTMENT_FEATURE
        ))
        assertFalse(WalletValuePolicy.isAllowed(
            WalletValueClass.DEPARTMENT_CREDIT,
            WalletValueAction.TRANSFER_TO_ANOTHER_USER,
            departmentId = "library"
        ))
    }

    @Test
    fun cannotMixDifferentWalletValueClasses() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletValuePolicy.requireSameValueClass(WalletValueClass.REAL_MONEY, WalletValueClass.LOYALTY_POINTS)
        }
        WalletValuePolicy.requireSameValueClass(WalletValueClass.LOYALTY_POINTS, WalletValueClass.LOYALTY_POINTS)
    }
}
