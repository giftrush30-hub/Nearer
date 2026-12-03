package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WalletDepartmentPurchaseIntentTest {
    @Test
    fun acceptsAValidNgnDepartmentOrder() {
        val intent = WalletDepartmentPurchaseIntent(
            purchaseId = "purchase-001",
            department = WalletDepartment.STUDIO,
            orderReference = "studio-export-001",
            itemTitle = "HD video export",
            amount = WalletMoney.ofMinorUnits(250000L, WalletCurrency.NGN)
        )
        assertEquals(WalletDepartment.STUDIO, intent.department)
        assertEquals(250000L, intent.amount.minorUnits)
        assertEquals(WalletValueClass.REAL_MONEY, intent.valueClass)
    }

    @Test
    fun rejectsEmptyOrOversizedOrderDetails() {
        val amount = WalletMoney.ofMinorUnits(100L, WalletCurrency.NGN)
        assertThrows(IllegalArgumentException::class.java) {
            WalletDepartmentPurchaseIntent("p1", WalletDepartment.LIBRARY, " ", "Book", amount)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletDepartmentPurchaseIntent("p2", WalletDepartment.LIBRARY, "order", " ", amount)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletDepartmentPurchaseIntent("p3", WalletDepartment.LIBRARY, "x".repeat(129), "Book", amount)
        }
    }

    @Test
    fun rejectsZeroAndNonNgnDepartmentPayments() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletDepartmentPurchaseIntent("p1", WalletDepartment.MOVIES, "movie-1", "Film", WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN))
        }
        assertThrows(IllegalArgumentException::class.java) {
            WalletDepartmentPurchaseIntent("p2", WalletDepartment.MOVIES, "movie-1", "Film", WalletMoney.ofMinorUnits(100L, WalletCurrency.USD))
        }
    }

    @Test
    fun everyCurrentDepartmentHasAnExplicitCheckoutBoundary() {
        assertEquals(
            setOf("MESSAGING", "SHARE", "STUDIO", "LIBRARY", "MOVIES", "BUSINESS_CENTER", "COMMUNITY", "GAMES", "ACADEMY", "OTHER"),
            WalletDepartment.values().map { it.name }.toSet()
        )
    }
}
