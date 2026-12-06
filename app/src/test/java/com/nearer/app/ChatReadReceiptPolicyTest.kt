package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatReadReceiptPolicyTest {
    @Test fun validatesBoundedUniqueReceiptPackets() {
        assertTrue(ChatReadReceiptPolicy.isValidPacket(1, listOf("m1", "m2"), 100L, 100L))
        assertFalse(ChatReadReceiptPolicy.isValidPacket(2, listOf("m1"), 100L, 100L))
        assertFalse(ChatReadReceiptPolicy.isValidPacket(1, listOf("m1", "m1"), 100L, 100L))
        assertFalse(ChatReadReceiptPolicy.isValidPacket(1, emptyList(), 100L, 100L))
        assertFalse(ChatReadReceiptPolicy.isValidPacket(1, listOf("m1"), 0L, 100L))
        assertFalse(ChatReadReceiptPolicy.isValidPacket(1, listOf("m1"), 400_000L, 100L))
        assertFalse(ChatReadReceiptPolicy.isValidPacket(1, (1..41).map { "m$it" }, 100L, 100L))
        assertFalse(ChatReadReceiptPolicy.isValidPacket(1, listOf("m\\u0000x"), 100L, 100L))
        assertFalse(ChatReadReceiptPolicy.isValidPacket(1, listOf("m\\u007fx"), 100L, 100L))
        assertFalse(ChatReadReceiptPolicy.isValidPacket(1, listOf("m\\nx"), 100L, 100L))
        assertTrue(ChatReadReceiptPolicy.isValidPacket(1, listOf("m1"), 400_100L, 100L))
        assertFalse(ChatReadReceiptPolicy.isValidPacket(1, listOf("m1"), Long.MAX_VALUE, Long.MAX_VALUE - 1L))
        assertFalse(ChatReadReceiptPolicy.isValidPacket(1, listOf("m1"), 100L, -1L))
    }

    @Test fun onlyIncomingMessagesInSelectedConversationBecomeRead() {
        assertTrue(ChatReadReceiptPolicy.shouldMarkRead(false, "PEER_A", "PEER_A", 0L, 0L))
        assertTrue(ChatReadReceiptPolicy.shouldMarkRead(false, "peer_a", "PEER_A", 0L, 0L))
        assertFalse(ChatReadReceiptPolicy.shouldMarkRead(false, " PEER_A", "PEER_A", 0L, 0L))
        assertFalse(ChatReadReceiptPolicy.shouldMarkRead(true, "PEER_A", "PEER_A", 0L, 0L))
        assertFalse(ChatReadReceiptPolicy.shouldMarkRead(false, "PEER_B", "PEER_A", 0L, 0L))
        assertFalse(ChatReadReceiptPolicy.shouldMarkRead(false, "PEER_A", "PEER_A", 0L, 100L))
        assertFalse(ChatReadReceiptPolicy.shouldMarkRead(false, "PEER_A", "PEER_A", 100L, 0L))
    }

    @Test fun pendingReceiptsCanRetryAfterReconnect() {
        assertTrue(ChatReadReceiptPolicy.shouldSendReceipt(false, "PEER_A", "PEER_A", 100L, 0L))
        assertTrue(ChatReadReceiptPolicy.shouldSendReceipt(false, "peer_a", "PEER_A", 100L, 0L))
        assertFalse(ChatReadReceiptPolicy.shouldSendReceipt(false, "PEER_A", "PEER_B", 100L, 0L))
        assertFalse(ChatReadReceiptPolicy.shouldSendReceipt(false, "PEER_A", "PEER_A", 0L, 0L))
        assertFalse(ChatReadReceiptPolicy.shouldSendReceipt(false, "PEER_A", "PEER_A", 100L, 200L))
        assertFalse(ChatReadReceiptPolicy.shouldSendReceipt(true, "PEER_A", "PEER_A", 100L, 0L))
    }

    @Test fun receiptOnlyUpdatesMessagesSentToAuthenticatedActor() {
        assertTrue(ChatReadReceiptPolicy.canApplyReceipt(true, "PEER_A", "PEER_A", 100L))
        assertTrue(ChatReadReceiptPolicy.canApplyReceipt(true, "peer_a", "PEER_A", 100L))
        assertFalse(ChatReadReceiptPolicy.canApplyReceipt(true, "PEER_B", "PEER_A", 100L))
        assertFalse(ChatReadReceiptPolicy.canApplyReceipt(true, "PEER_A", "PEER\\nA", 100L))
        assertFalse(ChatReadReceiptPolicy.canApplyReceipt(false, "PEER_A", "PEER_A", 100L))
        assertFalse(ChatReadReceiptPolicy.canApplyReceipt(true, "PEER_A", "", 100L))
        assertFalse(ChatReadReceiptPolicy.canApplyReceipt(true, "PEER_A", "PEER_A", 0L))
    }
}
