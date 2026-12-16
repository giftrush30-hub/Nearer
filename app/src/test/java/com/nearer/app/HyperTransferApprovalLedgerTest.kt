package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class HyperTransferApprovalLedgerTest {
    private fun offer(id: String = "a".repeat(64), name: String = "video.mp4", size: Long = 42) =
        HyperTransferTcpOfferCodec.Offer(id, name, size, "b".repeat(64))

    @Test fun incomingApprovalIsExactAndCanOnlyBeConsumedOnce() {
        val ledger = HyperTransferApprovalLedger()
        val item = offer()
        assertEquals(HyperTransferApprovalLedger.OfferResult.ADDED, ledger.recordIncomingOffer("ep1", "23456789ABCD", item))
        assertTrue(ledger.decideIncoming("ep1", "23456789ABCD", item.transferId, true))
        assertFalse(ledger.consumeApproval("ep1", "23456789ABCD", item.copy(name = "other.mp4"), HyperTransferApprovalLedger.Direction.INCOMING))
        assertTrue(ledger.consumeApproval("ep1", "23456789ABCD", item, HyperTransferApprovalLedger.Direction.INCOMING))
        assertFalse(ledger.consumeApproval("ep1", "23456789ABCD", item, HyperTransferApprovalLedger.Direction.INCOMING))
    }

    @Test fun approvalCannotCrossEndpointOrPeerIdentity() {
        val ledger = HyperTransferApprovalLedger()
        val item = offer()
        ledger.recordIncomingOffer("ep1", "23456789ABCD", item)
        ledger.decideIncoming("ep1", "23456789ABCD", item.transferId, true)
        assertFalse(ledger.consumeApproval("ep2", "23456789ABCD", item, HyperTransferApprovalLedger.Direction.INCOMING))
        assertFalse(ledger.consumeApproval("ep1", "23456789ABCE", item, HyperTransferApprovalLedger.Direction.INCOMING))
    }

    @Test fun senderRequiresMatchingRemoteApproval() {
        val ledger = HyperTransferApprovalLedger()
        val item = offer()
        ledger.recordOutgoingOffer("ep1", "23456789ABCD", item)
        assertFalse(ledger.consumeApproval("ep1", "23456789ABCD", item, HyperTransferApprovalLedger.Direction.OUTGOING))
        assertFalse(ledger.recordRemoteDecision("ep1", "23456789ABCD", HyperTransferTcpOfferCodec.decisionFor(offer("c".repeat(64)), true)))
        assertTrue(ledger.recordRemoteDecision("ep1", "23456789ABCD", HyperTransferTcpOfferCodec.decisionFor(item, true)))
        assertTrue(ledger.consumeApproval("ep1", "23456789ABCD", item, HyperTransferApprovalLedger.Direction.OUTGOING))
    }

    @Test fun approvalDecisionMustMatchTheOfferNonceAndFullFingerprint() {
        val ledger = HyperTransferApprovalLedger()
        val item = offer()
        ledger.recordOutgoingOffer("ep1", "23456789ABCD", item)
        val staleNonce = HyperTransferTcpOfferCodec.decisionFor(item.copy(nonce = "c".repeat(32)), true)
        val alteredDigest = HyperTransferTcpOfferCodec.decisionFor(item.copy(name = "other.mp4"), true)
        assertFalse(ledger.recordRemoteDecision("ep1", "23456789ABCD", staleNonce))
        assertFalse(ledger.recordRemoteDecision("ep1", "23456789ABCD", alteredDigest))
        assertTrue(ledger.recordRemoteDecision("ep1", "23456789ABCD", HyperTransferTcpOfferCodec.decisionFor(item, true)))
    }

    @Test fun declineAndConflictingDuplicateNeverAuthorize() {
        val ledger = HyperTransferApprovalLedger()
        val item = offer()
        ledger.recordIncomingOffer("ep1", "23456789ABCD", item)
        assertEquals(HyperTransferApprovalLedger.OfferResult.CONFLICT,
            ledger.recordIncomingOffer("ep1", "23456789ABCD", item.copy(name = "changed.mp4")))
        assertTrue(ledger.decideIncoming("ep1", "23456789ABCD", item.transferId, false))
        assertFalse(ledger.consumeApproval("ep1", "23456789ABCD", item, HyperTransferApprovalLedger.Direction.INCOMING))
    }

    @Test fun entriesExpireAndEndpointCleanupRemovesPendingAuthorization() {
        var now = 1000L
        val ledger = HyperTransferApprovalLedger(nowMillis = { now }, lifetimeMillis = 100, maximumEntries = 2)
        val first = offer()
        ledger.recordIncomingOffer("ep1", "23456789ABCD", first)
        ledger.decideIncoming("ep1", "23456789ABCD", first.transferId, true)
        ledger.clearEndpoint("ep1")
        assertFalse(ledger.consumeApproval("ep1", "23456789ABCD", first, HyperTransferApprovalLedger.Direction.INCOMING))
        val second = offer("c".repeat(64))
        ledger.recordIncomingOffer("ep2", "23456789ABCE", second)
        ledger.decideIncoming("ep2", "23456789ABCE", second.transferId, true)
        now += 101
        assertFalse(ledger.consumeApproval("ep2", "23456789ABCE", second, HyperTransferApprovalLedger.Direction.INCOMING))
    }
    @Test fun failedOfferSendRemovesOnlyThatOffer() {
        val ledger = HyperTransferApprovalLedger()
        val first = offer("a".repeat(64))
        val second = offer("c".repeat(64))
        ledger.recordOutgoingOffer("ep|one", "23456789ABCD", first)
        ledger.recordOutgoingOffer("ep|one", "23456789ABCD", second)
        assertTrue(ledger.removeOffer("ep|one", "23456789ABCD", first.transferId, HyperTransferApprovalLedger.Direction.OUTGOING))
        assertFalse(ledger.recordRemoteDecision("ep|one", "23456789ABCD", HyperTransferTcpOfferCodec.decisionFor(first, true)))
        assertTrue(ledger.recordRemoteDecision("ep|one", "23456789ABCD", HyperTransferTcpOfferCodec.decisionFor(second, true)))
    }

    @Test fun failedDecisionDeliveryRollsBackOnlyThePendingDecision() {
        val ledger = HyperTransferApprovalLedger()
        val item = offer()
        ledger.recordIncomingOffer("ep1", "23456789ABCD", item)
        assertTrue(ledger.decideIncoming("ep1", "23456789ABCD", item.transferId, true))
        assertTrue(ledger.rollbackIncomingDecision("ep1", "23456789ABCD", item.transferId, true))
        assertFalse(ledger.consumeApproval("ep1", "23456789ABCD", item, HyperTransferApprovalLedger.Direction.INCOMING))
        assertTrue(ledger.decideIncoming("ep1", "23456789ABCD", item.transferId, true))
        assertFalse(ledger.rollbackIncomingDecision("ep1", "23456789ABCD", item.transferId, false))
        assertTrue(ledger.consumeApproval("ep1", "23456789ABCD", item, HyperTransferApprovalLedger.Direction.INCOMING))
    }

    @Test fun endpointIdentifiersAreCaseSensitiveAndDelimiterSafe() {
        val ledger = HyperTransferApprovalLedger()
        val first = offer()
        val second = offer("c".repeat(64))
        ledger.recordIncomingOffer("Peer-A", "23456789ABCD", first)
        ledger.recordIncomingOffer("peer-a", "23456789ABCD", second)
        ledger.decideIncoming("Peer-A", "23456789ABCD", first.transferId, true)
        ledger.decideIncoming("peer-a", "23456789ABCD", second.transferId, true)
        assertTrue(ledger.consumeApproval("Peer-A", "23456789ABCD", first, HyperTransferApprovalLedger.Direction.INCOMING))
        assertTrue(ledger.consumeApproval("peer-a", "23456789ABCD", second, HyperTransferApprovalLedger.Direction.INCOMING))
    }

}
