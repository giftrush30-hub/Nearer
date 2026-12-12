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
            ownerPeerId = "23456789ABCD",
            memberPeerIds = listOf("23456789ABCD", "3456789ABCDE")
        )
        assertTrue(CommunityGroupPolicy.canManageGroup(group, "23456789ABCD"))
        assertFalse(CommunityGroupPolicy.canManageGroup(group, "3456789ABCDE"))
        assertFalse(CommunityGroupPolicy.canManageGroup(group, null))
    }

    @Test fun membershipUsesStablePeerIds() {
        val group = CommunityGroup(
            code = "123456",
            name = "Class",
            members = listOf("Member"),
            memberPeerIds = listOf("3456789ABCDE")
        )
        assertTrue(CommunityGroupPolicy.isMember(group, "3456789ABCDE"))
        assertFalse(CommunityGroupPolicy.isMember(group, "56789ABCDEFG"))
        assertFalse(CommunityGroupPolicy.isMember(group, ""))
    }
    @Test fun onlyTheOwnerCanRemoveANonOwnerMember() {
        val group = CommunityGroup(
            code = "123456",
            name = "Class",
            members = listOf("Owner", "Member", "Friend"),
            ownerPeerId = "23456789ABCD",
            memberPeerIds = listOf("23456789ABCD", "3456789ABCDE", "456789ABCDEF")
        )
        val updated = CommunityGroupPolicy.removeMember(group, "23456789ABCD", "3456789ABCDE")
        assertEquals(listOf("Owner", "Friend"), updated?.members)
        assertEquals(listOf("23456789ABCD", "456789ABCDEF"), updated?.memberPeerIds)
        assertNull(CommunityGroupPolicy.removeMember(group, "3456789ABCDE", "456789ABCDEF"))
        assertNull(CommunityGroupPolicy.removeMember(group, "23456789ABCD", "23456789ABCD"))
        assertNull(CommunityGroupPolicy.removeMember(group, "23456789ABCD", "6789ABCDEFGH"))
    }

    @Test fun ownerAndMemberChecksNormalizeStableIds() {
        val group = CommunityGroup(
            code = "123456", name = "Class", members = listOf("Owner", "Member"),
            ownerPeerId = "23456789abcd", memberPeerIds = listOf("23456789abcd", "3456789abcde")
        )
        assertTrue(CommunityGroupPolicy.canManageGroup(group, "23456789ABCD"))
        assertTrue(CommunityGroupPolicy.isMember(group, "3456789Abcde"))
        assertFalse(CommunityGroupPolicy.canManageGroup(group, "3456789ABCDE"))
        val removed = CommunityGroupPolicy.removeMember(group, "23456789ABCD", "3456789ABCDE")
        assertEquals(listOf("23456789abcd"), removed?.memberPeerIds)
        assertEquals(listOf("Owner"), removed?.members)
    }

    @Test fun removalDoesNotGuessNameAlignmentWhenLegacyRosterListsDiffer() {
        val group = CommunityGroup(
            code = "123456", name = "Class",
            members = listOf("Owner", "Old display label", "Another label"),
            ownerPeerId = "23456789ABCD",
            memberPeerIds = listOf("23456789ABCD", "3456789ABCDE")
        )
        val updated = CommunityGroupPolicy.removeMember(group, "23456789ABCD", "3456789ABCDE")
        assertEquals(listOf("23456789ABCD"), updated?.memberPeerIds)
        // The identity list is authoritative; mismatched legacy labels are preserved
        // rather than deleting a possibly unrelated person's name.
        assertEquals(group.members, updated?.members)
    }

    @Test fun removalDropsAllCaseVariantsOfTheSameStableIdentity() {
        val group = CommunityGroup(
            code = "123456", name = "Class",
            members = listOf("Owner", "Member", "Duplicate"),
            ownerPeerId = "23456789ABCD",
            memberPeerIds = listOf("23456789ABCD", "3456789abcde", "3456789ABCDE")
        )
        val updated = CommunityGroupPolicy.removeMember(group, "23456789abcd", "3456789ABCDE")
        assertEquals(listOf("23456789ABCD"), updated?.memberPeerIds)
        // With duplicate identity rows the label list cannot be safely aligned.
        assertEquals(group.members, updated?.members)
    }

    @Test fun malformedStableIdsCannotManageOrRemoveGroupMembers() {
        val group = CommunityGroup(
            code = "123456", name = "Class", members = listOf("Owner", "Member"),
            ownerPeerId = "23456789ABCD", memberPeerIds = listOf("23456789ABCD", "3456789ABCDE")
        )
        assertFalse(CommunityGroupPolicy.canManageGroup(group, "PEER OWNER"))
        assertFalse(CommunityGroupPolicy.isMember(group, "PEER\nMEMBER"))
        assertNull(CommunityGroupPolicy.removeMember(group, "PEER OWNER", "3456789ABCDE"))
        assertNull(CommunityGroupPolicy.removeMember(group, "23456789ABCD", ""))
    }
}