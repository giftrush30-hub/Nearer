package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UnifiedChatThreadIdentityPolicyTest {
    @Test fun nearbyAndOnlineIdsStaySeparateWithoutVerifiedLink() {
        val nearby = UnifiedChatThreadIdentityPolicy.canonicalKey(
            ChatThreadIdentity.NearbyPeer("peer-123"), emptyList()
        )
        val online = UnifiedChatThreadIdentityPolicy.canonicalKey(
            ChatThreadIdentity.OnlineConversation("peer-123"), emptyList()
        )
        assertNotEquals(nearby, online)
    }

    @Test fun verifiedLinkUnifiesTheSamePersonAcrossTransports() {
        val link = VerifiedChatIdentityLink("peer-123", "conversation-9")
        val nearby = UnifiedChatThreadIdentityPolicy.canonicalKey(
            ChatThreadIdentity.NearbyPeer("peer-123"), listOf(link)
        )
        val online = UnifiedChatThreadIdentityPolicy.canonicalKey(
            ChatThreadIdentity.OnlineConversation("conversation-9"), listOf(link)
        )
        assertEquals(nearby, online)
    }

    @Test fun displayNamesCannotCreateIdentityLinks() {
        val nearby = UnifiedChatThreadIdentityPolicy.canonicalKey(
            ChatThreadIdentity.NearbyPeer("peer-ada"), emptyList()
        )
        val online = UnifiedChatThreadIdentityPolicy.canonicalKey(
            ChatThreadIdentity.OnlineConversation("online-ada"), emptyList()
        )
        assertNotEquals(nearby, online)
    }

    @Test fun groupsNeverMergeIntoOneToOnePeerThreads() {
        val link = VerifiedChatIdentityLink("peer-123", "conversation-9")
        val direct = UnifiedChatThreadIdentityPolicy.canonicalKey(
            ChatThreadIdentity.OnlineConversation("conversation-9"), listOf(link)
        )
        val group = UnifiedChatThreadIdentityPolicy.canonicalKey(
            ChatThreadIdentity.OnlineGroup("conversation-9"), listOf(link)
        )
        assertNotEquals(direct, group)
    }

    @Test fun ambiguousLinksAreRejectedInsteadOfGuessing() {
        val links = UnifiedChatThreadIdentityPolicy.validLinks(
            listOf(
                VerifiedChatIdentityLink("peer-a", "conversation-x"),
                VerifiedChatIdentityLink("peer-b", "conversation-x")
            )
        )
        assertEquals(emptyList<VerifiedChatIdentityLink>(), links)
        assertEquals(
            "online:conversation-x",
            UnifiedChatThreadIdentityPolicy.canonicalKey(
                ChatThreadIdentity.OnlineConversation("conversation-x"), links
            )
        )
    }

    @Test fun invalidIdsAreRejected() {
        assertNull(UnifiedChatThreadIdentityPolicy.nearbyKey("  "))
        assertNull(UnifiedChatThreadIdentityPolicy.onlineKey("x".repeat(161), false))
    }

    @Test fun onePeerCannotSilentlyMapToTwoOnlineConversations() {
        val links = UnifiedChatThreadIdentityPolicy.validLinks(
            listOf(
                VerifiedChatIdentityLink("peer-a", "conversation-x"),
                VerifiedChatIdentityLink("peer-a", "conversation-y")
            )
        )
        assertEquals(emptyList<VerifiedChatIdentityLink>(), links)
    }
}
