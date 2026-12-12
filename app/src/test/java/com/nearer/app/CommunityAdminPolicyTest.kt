package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class CommunityAdminPolicyTest {
    @Test fun ownersAndAdminsHaveDistinctPowers() {
        assertTrue(CommunityAdminPolicy.mayPerform(CommunityAdminPolicy.Role.ADMIN, CommunityAdminPolicy.Action.CREATE_POLL))
        assertFalse(CommunityAdminPolicy.mayPerform(CommunityAdminPolicy.Role.MEMBER, CommunityAdminPolicy.Action.INVITE))
        assertFalse(CommunityAdminPolicy.mayPerform(CommunityAdminPolicy.Role.ADMIN, CommunityAdminPolicy.Action.TRANSFER_OWNERSHIP))
    }

    @Test fun adminsCannotRemoveOwnersOrOtherAdmins() {
        assertFalse(CommunityAdminPolicy.mayPerform(CommunityAdminPolicy.Role.ADMIN, CommunityAdminPolicy.Action.REMOVE_MEMBER, CommunityAdminPolicy.Role.OWNER))
        assertFalse(CommunityAdminPolicy.mayPerform(CommunityAdminPolicy.Role.ADMIN, CommunityAdminPolicy.Action.CHANGE_ROLE, CommunityAdminPolicy.Role.ADMIN))
        assertFalse(CommunityAdminPolicy.mayPerform(CommunityAdminPolicy.Role.ADMIN, CommunityAdminPolicy.Action.REMOVE_MEMBER, CommunityAdminPolicy.Role.MEMBER))
    }

    @Test fun ownerCannotRemoveOrDemoteTheirOwnOwnerIdentity() {
        assertFalse(CommunityAdminPolicy.mayPerform(CommunityAdminPolicy.Role.OWNER,
            CommunityAdminPolicy.Action.REMOVE_MEMBER, CommunityAdminPolicy.Role.OWNER))
        assertFalse(CommunityAdminPolicy.mayPerform(CommunityAdminPolicy.Role.OWNER,
            CommunityAdminPolicy.Action.CHANGE_ROLE, CommunityAdminPolicy.Role.OWNER))
    }

    @Test fun adminsCanModerateOrdinaryMemberMessagesButNotOwnerOrAdminMessages() {
        assertTrue(CommunityAdminPolicy.mayPerform(CommunityAdminPolicy.Role.ADMIN,
            CommunityAdminPolicy.Action.MODERATE_MESSAGE, CommunityAdminPolicy.Role.MEMBER))
        assertFalse(CommunityAdminPolicy.mayPerform(CommunityAdminPolicy.Role.ADMIN,
            CommunityAdminPolicy.Action.MODERATE_MESSAGE, CommunityAdminPolicy.Role.ADMIN))
        assertFalse(CommunityAdminPolicy.mayPerform(CommunityAdminPolicy.Role.MEMBER,
            CommunityAdminPolicy.Action.MODERATE_MESSAGE, CommunityAdminPolicy.Role.MEMBER))
        assertTrue(CommunityAdminPolicy.mayPerform(CommunityAdminPolicy.Role.OWNER,
            CommunityAdminPolicy.Action.MODERATE_MESSAGE, CommunityAdminPolicy.Role.ADMIN))
    }

    @Test fun adminRosterMustBeMembersAndExcludeOwner() {
        assertTrue(CommunityAdminPolicy.validAdminRoster("23456789ABCD", listOf("3456789ABCDE"), setOf("23456789ABCD", "3456789ABCDE", "456789ABCDEF")))
        assertFalse(CommunityAdminPolicy.validAdminRoster("23456789ABCD", listOf("56789ABCDEFG"), setOf("23456789ABCD", "456789ABCDEF")))
        assertFalse(CommunityAdminPolicy.validAdminRoster("23456789ABCD", listOf("23456789ABCD"), setOf("23456789ABCD", "456789ABCDEF")))
    }
}
