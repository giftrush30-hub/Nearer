package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerOnlineSessionPolicyTest {
    @Test
    fun refreshOnlyOnUnauthorizedAuthenticatedRequestsWithRefreshToken() {
        assertTrue(NeaRerOnlineSessionPolicy.shouldAttemptRefresh(401, true, true, false))
        assertFalse(NeaRerOnlineSessionPolicy.shouldAttemptRefresh(403, true, true, false))
        assertFalse(NeaRerOnlineSessionPolicy.shouldAttemptRefresh(401, false, true, false))
        assertFalse(NeaRerOnlineSessionPolicy.shouldAttemptRefresh(401, true, false, false))
        assertFalse(NeaRerOnlineSessionPolicy.shouldAttemptRefresh(401, true, true, true))
    }

    @Test
    fun onlyTerminalRefreshFailuresClearTheStoredSession() {
        assertTrue(NeaRerOnlineSessionPolicy.shouldClearSession(400))
        assertTrue(NeaRerOnlineSessionPolicy.shouldClearSession(401))
        assertTrue(NeaRerOnlineSessionPolicy.shouldClearSession(403))
        assertFalse(NeaRerOnlineSessionPolicy.shouldClearSession(429))
        assertFalse(NeaRerOnlineSessionPolicy.shouldClearSession(503))
        assertFalse(NeaRerOnlineSessionPolicy.shouldClearSession(null))
    }
}
