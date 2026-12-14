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
    fun openConversationRefreshesFrequentlyForNearLiveDelivery() {
        assertEquals(
            3_000L,
            OnlineChatPollingPolicy.intervalMillis(
                hasSession = true,
                conversationId = "conversation-1",
                newChatOnly = false
            )
        )
    }

    @Test
    fun inboxRefreshesOftenEnoughToSurfaceNewConversations() {
        assertEquals(
            15_000L,
            OnlineChatPollingPolicy.intervalMillis(
                hasSession = true,
                conversationId = null,
                newChatOnly = false
            )
        )
    }

    @Test
    fun failedRefreshesBackOffAndAreCappedAtTwoMinutes() {
        assertEquals(3_000L, OnlineChatPollingPolicy.nextDelayMillis(3_000L, 0))
        assertEquals(6_000L, OnlineChatPollingPolicy.nextDelayMillis(3_000L, 1))
        assertEquals(12_000L, OnlineChatPollingPolicy.nextDelayMillis(3_000L, 2))
        assertEquals(24_000L, OnlineChatPollingPolicy.nextDelayMillis(3_000L, 3))
        assertEquals(48_000L, OnlineChatPollingPolicy.nextDelayMillis(3_000L, 4))
        assertEquals(120_000L, OnlineChatPollingPolicy.nextDelayMillis(3_000L, 10))
    }

    @Test
    fun successfulRefreshCanReturnToBaseInterval() {
        assertEquals(15_000L, OnlineChatPollingPolicy.nextDelayMillis(15_000L, 0))
    }
}
