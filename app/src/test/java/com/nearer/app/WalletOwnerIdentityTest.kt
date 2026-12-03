package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WalletOwnerIdentityTest {
    @Test
    fun namespacesCurrentStableProfileId() {
        assertEquals(
            "nearer-profile:23456789ABCD",
            WalletOwnerIdentity.fromPublicId("23456789abcd")
        )
    }

    @Test
    fun retainsLegacyProfileIdCompatibility() {
        assertEquals(
            "nearer-profile:A1B2C3",
            WalletOwnerIdentity.fromPublicId("a1b2c3")
        )
    }

    @Test
    fun rejectsMissingOrMalformedProfileIdentity() {
        assertNull(WalletOwnerIdentity.fromPublicId(null))
        assertNull(WalletOwnerIdentity.fromPublicId(""))
        assertNull(WalletOwnerIdentity.fromPublicId("not-a-nearer-id"))
    }

    @Test
    fun sameProfileMapsToSameOwnerAcrossRestarts() {
        val first = WalletOwnerIdentity.fromPublicId("23456789ABCD")
        val second = WalletOwnerIdentity.fromPublicId("23456789ABCD")
        assertEquals(first, second)
    }
}
