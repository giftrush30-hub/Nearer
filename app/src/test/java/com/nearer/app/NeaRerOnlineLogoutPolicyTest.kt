package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerOnlineLogoutPolicyTest {
    @Test
    fun localLogoutCanAlwaysProceedButServerRevocationNeedsNetworkAndToken() {
        assertTrue(NeaRerOnlineSessionPolicy.shouldAttemptServerLogout(true, true))
        assertFalse(NeaRerOnlineSessionPolicy.shouldAttemptServerLogout(false, true))
        assertFalse(NeaRerOnlineSessionPolicy.shouldAttemptServerLogout(true, false))
        assertFalse(NeaRerOnlineSessionPolicy.shouldAttemptServerLogout(false, false))
    }
}
