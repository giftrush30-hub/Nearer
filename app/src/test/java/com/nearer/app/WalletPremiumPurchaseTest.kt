package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class WalletPremiumPurchaseTest {
    private fun offer(
        price: WalletMoney = WalletMoney.ofMinorUnits(100000L, WalletCurrency.NGN),
        duration: WalletPurchaseDuration = WalletPurchaseDuration.ONE_TIME
    ) = WalletPremiumOffer(
        productId = "studio.pro.effects",
        department = WalletDepartment.STUDIO,
        title = "Premium movie effects",
        description = "Unlock additional editing effects.",
        price = price,
        duration = duration
    )

    @Test
    fun acceptsOneTimeAndMonthlyOffersWithoutHardCodingPrices() {
        assertEquals(WalletPurchaseDuration.ONE_TIME, offer().duration)
        assertEquals(WalletPurchaseDuration.MONTHLY, offer(duration = WalletPurchaseDuration.MONTHLY).duration)
        assertEquals(100000L, offer().price.minorUnits)
    }

    @Test
    fun rejectsInvalidProductIdsAndNonNgnOrZeroPrices() {
        assertThrows(IllegalArgumentException::class.java) {
            offer().copy(productId = " ")
        }
        assertThrows(IllegalArgumentException::class.java) {
            offer(price = WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN))
        }
        assertThrows(IllegalArgumentException::class.java) {
            offer(price = WalletMoney.ofMinorUnits(100L, WalletCurrency.USD))
        }
    }

    @Test
    fun purchaseRequestRequiresOwnerAndStableIdempotencyKey() {
        val valid = WalletPremiumPurchaseRequest(
            purchaseId = "purchase-1",
            ownerId = "local-owner",
            offer = offer(),
            idempotencyKey = "wallet-purchase:owner:000001"
        )
        assertEquals("studio.pro.effects", valid.offer.productId)

        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(ownerId = " ")
        }
        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(idempotencyKey = "short")
        }
    }

    @Test
    fun lifetimeEntitlementStaysActiveAfterGrantTime() {
        val entitlement = WalletPremiumEntitlement(
            ownerId = "owner",
            productId = "studio.pro.effects",
            purchaseId = "purchase-1",
            grantedAtEpochMillis = 100L,
            expiresAtEpochMillis = null
        )
        assertFalse(entitlement.isActiveAt(99L))
        assertTrue(entitlement.isActiveAt(100L))
        assertTrue(entitlement.isActiveAt(Long.MAX_VALUE))
    }

    @Test
    fun monthlyEntitlementExpiresAtTheExactExpiryBoundary() {
        val entitlement = WalletPremiumEntitlement(
            ownerId = "owner",
            productId = "studio.pro.effects",
            purchaseId = "purchase-2",
            grantedAtEpochMillis = 100L,
            expiresAtEpochMillis = 200L
        )
        assertTrue(entitlement.isActiveAt(199L))
        assertFalse(entitlement.isActiveAt(200L))
    }

    @Test
    fun rejectsAnExpiryBeforeOrAtGrantTime() {
        assertThrows(IllegalArgumentException::class.java) {
            WalletPremiumEntitlement("owner", "product", "purchase", 200L, 200L)
        }
    }
}
