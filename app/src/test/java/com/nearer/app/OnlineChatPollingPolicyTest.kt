package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnlineChatPollingPolicyTest {
    @Test
    fun signedOutUsersDoNotPoll() {
        assertNull(
            OnlineChatPollingPolicy.intervalMillis(
                hasSession = false,
                conversationId = null,
                newChatOnly = false
            )
        )
    }

    @Test
    fun newChatSearchDoesNotPollAnInbox() {
        assertNull(
            OnlineChatPollingPolicy.intervalMillis(
                hasSession = true,
                conversationId = null,
                newChatOnly = true
            )
        )
    }

    @Test
    fun openConversationUsesTenSecondReconciliationFallback() {
        assertEquals(
            10_000L,
            OnlineChatPollingPolicy.intervalMillis(
                hasSession = true,
                conversationId = "conversation-1",
                newChatOnly = false
            )
        )
    }

    @Test
    fun inboxUsesThirtySecondReconciliationFallback() {
        assertEquals(
            30_000L,
            OnlineChatPollingPolicy.intervalMillis(
                hasSession = true,
                conversationId = null,
                newChatOnly = false
            )
        )
    }

    @Test
    fun failedRefreshesBackOffAndAreCappedAtTwoMinutes() {
        assertEquals(10_000L, OnlineChatPollingPolicy.nextDelayMillis(10_000L, 0))
        assertEquals(20_000L, OnlineChatPollingPolicy.nextDelayMillis(10_000L, 1))
        assertEquals(40_000L, OnlineChatPollingPolicy.nextDelayMillis(10_000L, 2))
        assertEquals(80_000L, OnlineChatPollingPolicy.nextDelayMillis(10_000L, 3))
        assertEquals(120_000L, OnlineChatPollingPolicy.nextDelayMillis(10_000L, 4))
        assertEquals(120_000L, OnlineChatPollingPolicy.nextDelayMillis(10_000L, 10))
    }

    @Test
    fun successfulRefreshReturnsToTheConfiguredFallbackInterval() {
        assertEquals(30_000L, OnlineChatPollingPolicy.nextDelayMillis(30_000L, 0))
    }
}
