package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommunityGroupPolicyTest {
    @Test fun groupNamesAreTrimmedAndWhitespaceIsMadeSimple() {
        assertEquals("Church Youth", CommunityGroupPolicy.normalizeName("  Church   Youth  "))
    }

    @Test fun blankOrOverlongGroupNamesAreRejected() {
        assertNull(CommunityGroupPolicy.normalizeName("   "))
        assertNull(CommunityGroupPolicy.normalizeName("A".repeat(33)))
        assertEquals("A".repeat(32), CommunityGroupPolicy.normalizeName("A".repeat(32)))
    }

    @Test fun inviteCodesMustContainExactlySixDigits() {
        assertEquals("123456", CommunityGroupPolicy.normalizeInviteCode("12-34 56"))
        assertNull(CommunityGroupPolicy.normalizeInviteCode("12345"))
        assertNull(CommunityGroupPolicy.normalizeInviteCode("1234567"))
        assertNull(CommunityGroupPolicy.normalizeInviteCode("ABCDEF"))
    }

    @Test fun onlyTheRecordedOwnerCanManageAGroup() {
        val group = CommunityGroup(
            code = "123456",
            name = "Class",
            members = listOf("Owner", "Member"),
            ownerPeerId = "PEER_OWNER",
            memberPeerIds = listOf("PEER_OWNER", "PEER_MEMBER")
        )
        assertTrue(CommunityGroupPolicy.canManageGroup(group, "PEER_OWNER"))
        assertFalse(CommunityGroupPolicy.canManageGroup(group, "PEER_MEMBER"))
        assertFalse(CommunityGroupPolicy.canManageGroup(group, null))
    }

    @Test fun membershipUsesStablePeerIds() {
        val group = CommunityGroup(
            code = "123456",
            name = "Class",
            members = listOf("Member"),
            memberPeerIds = listOf("PEER_MEMBER")
        )
        assertTrue(CommunityGroupPolicy.isMember(group, "PEER_MEMBER"))
        assertFalse(CommunityGroupPolicy.isMember(group, "PEER_OTHER"))
        assertFalse(CommunityGroupPolicy.isMember(group, ""))
    }
    @Test fun onlyTheOwnerCanRemoveANonOwnerMember() {
        val group = CommunityGroup(
            code = "123456",
            name = "Class",
            members = listOf("Owner", "Member", "Friend"),
            ownerPeerId = "PEER_OWNER",
            memberPeerIds = listOf("PEER_OWNER", "PEER_MEMBER", "PEER_FRIEND")
        )
        val updated = CommunityGroupPolicy.removeMember(group, "PEER_OWNER", "PEER_MEMBER")
        assertEquals(listOf("Owner", "Friend"), updated?.members)
        assertEquals(listOf("PEER_OWNER", "PEER_FRIEND"), updated?.memberPeerIds)
        assertNull(CommunityGroupPolicy.removeMember(group, "PEER_MEMBER", "PEER_FRIEND"))
        assertNull(CommunityGroupPolicy.removeMember(group, "PEER_OWNER", "PEER_OWNER"))
        assertNull(CommunityGroupPolicy.removeMember(group, "PEER_OWNER", "PEER_MISSING"))
    }

    @Test fun ownerAndMemberChecksNormalizeStableIds() {
        val group = CommunityGroup(
            code = "123456", name = "Class", members = listOf("Owner", "Member"),
            ownerPeerId = "peer_owner", memberPeerIds = listOf("peer_owner", "peer_member")
        )
        assertTrue(CommunityGroupPolicy.canManageGroup(group, "PEER_OWNER"))
        assertTrue(CommunityGroupPolicy.isMember(group, "Peer_Member"))
        assertFalse(CommunityGroupPolicy.canManageGroup(group, "PEER_MEMBER"))
        val removed = CommunityGroupPolicy.removeMember(group, "PEER_OWNER", "PEER_MEMBER")
        assertEquals(listOf("peer_owner"), removed?.memberPeerIds)
        assertEquals(listOf("Owner"), removed?.members)
    }

    @Test fun removalDoesNotGuessNameAlignmentWhenLegacyRosterListsDiffer() {
        val group = CommunityGroup(
            code = "123456", name = "Class",
            members = listOf("Owner", "Old display label", "Another label"),
            ownerPeerId = "PEER_OWNER",
            memberPeerIds = listOf("PEER_OWNER", "PEER_MEMBER")
        )
        val updated = CommunityGroupPolicy.removeMember(group, "PEER_OWNER", "PEER_MEMBER")
        assertEquals(listOf("PEER_OWNER"), updated?.memberPeerIds)
        // The identity list is authoritative; mismatched legacy labels are preserved
        // rather than deleting a possibly unrelated person's name.
        assertEquals(group.members, updated?.members)
    }

    @Test fun removalDropsAllCaseVariantsOfTheSameStableIdentity() {
        val group = CommunityGroup(
            code = "123456", name = "Class",
            members = listOf("Owner", "Member", "Duplicate"),
            ownerPeerId = "PEER_OWNER",
            memberPeerIds = listOf("PEER_OWNER", "peer_member", "PEER_MEMBER")
        )
        val updated = CommunityGroupPolicy.removeMember(group, "peer_owner", "PEER_MEMBER")
        assertEquals(listOf("PEER_OWNER"), updated?.memberPeerIds)
        // With duplicate identity rows the label list cannot be safely aligned.
        assertEquals(group.members, updated?.members)
    }

    @Test fun malformedStableIdsCannotManageOrRemoveGroupMembers() {
        val group = CommunityGroup(
            code = "123456", name = "Class", members = listOf("Owner", "Member"),
            ownerPeerId = "PEER_OWNER", memberPeerIds = listOf("PEER_OWNER", "PEER_MEMBER")
        )
        assertFalse(CommunityGroupPolicy.canManageGroup(group, "PEER OWNER"))
        assertFalse(CommunityGroupPolicy.isMember(group, "PEER\nMEMBER"))
        assertNull(CommunityGroupPolicy.removeMember(group, "PEER OWNER", "PEER_MEMBER"))
        assertNull(CommunityGroupPolicy.removeMember(group, "PEER_OWNER", ""))
    }
}