package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GiftRushOnlineSessionPolicyTest {
    @Test
    fun refreshOnlyOnUnauthorizedAuthenticatedRequestsWithRefreshToken() {
        assertTrue(GiftRushOnlineSessionPolicy.shouldAttemptRefresh(401, true, true, false))
        assertFalse(GiftRushOnlineSessionPolicy.shouldAttemptRefresh(403, true, true, false))
        assertFalse(GiftRushOnlineSessionPolicy.shouldAttemptRefresh(401, false, true, false))
        assertFalse(GiftRushOnlineSessionPolicy.shouldAttemptRefresh(401, true, false, false))
        assertFalse(GiftRushOnlineSessionPolicy.shouldAttemptRefresh(401, true, true, true))
    }

    @Test
    fun onlyTerminalRefreshFailuresClearTheStoredSession() {
        assertTrue(GiftRushOnlineSessionPolicy.shouldClearSession(400))
        assertTrue(GiftRushOnlineSessionPolicy.shouldClearSession(401))
        assertTrue(GiftRushOnlineSessionPolicy.shouldClearSession(403))
        assertFalse(GiftRushOnlineSessionPolicy.shouldClearSession(429))
        assertFalse(GiftRushOnlineSessionPolicy.shouldClearSession(503))
        assertFalse(GiftRushOnlineSessionPolicy.shouldClearSession(null))
    }
}
