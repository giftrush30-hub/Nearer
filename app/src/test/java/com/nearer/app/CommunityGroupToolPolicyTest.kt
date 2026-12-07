package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class CommunityGroupToolPolicyTest {
    private val owner = "OWNER"
    private val member = "MEMBER"
    private val admins = setOf("ADMIN")
    private val members = setOf(owner, "ADMIN", member)

    @Test fun adminCanCreatePollAndMembersCanChangeTheirVote() {
        val poll = CommunityGroupToolPolicy.create(
            "poll-1", "123456", "POLL", "Lunch?", listOf("Rice", "Beans"),
            null, "ADMIN", 100L, CommunityAdminPolicy.Role.ADMIN
        )!!
        val voted = CommunityGroupToolPolicy.vote(poll, member, 1, true)!!
        assertEquals(1, voted.votes[member])
        assertEquals(0, CommunityGroupToolPolicy.vote(voted, member, 0, true)!!.votes[member])
        assertNull(CommunityGroupToolPolicy.vote(voted, "OUTSIDER", 0, false))
    }

    @Test fun eventRsvpIsMemberOnlyAndCanBeUpdated() {
        val event = CommunityGroupToolPolicy.create(
            "event-1", "123456", "EVENT", "Meeting", emptyList(),
            100_000L, owner, 100L, CommunityAdminPolicy.Role.OWNER
        )!!
        val rsvp = CommunityGroupToolPolicy.rsvp(event, member, "yes", true)!!
        assertEquals("yes", rsvp.rsvps[member])
        assertEquals("maybe", CommunityGroupToolPolicy.rsvp(rsvp, member, "maybe", true)!!.rsvps[member])
        assertNull(CommunityGroupToolPolicy.rsvp(event, "OUTSIDER", "yes", false))
    }

    @Test fun onlyOwnerOrAdminCanCloseToolsAndInviteNonMembers() {
        val poll = CommunityGroupToolPolicy.create(
            "poll-2", "123456", "POLL", "Lunch?", listOf("A", "B"),
            null, owner, 100L, CommunityAdminPolicy.Role.OWNER
        )!!
        assertNotNull(CommunityGroupToolPolicy.close(poll, "ADMIN", owner, admins))
        assertNull(CommunityGroupToolPolicy.close(poll, member, owner, admins))
        assertTrue(CommunityGroupToolPolicy.mayInvite(owner, owner, admins, "NEW_PEER", members))
        assertFalse(CommunityGroupToolPolicy.mayInvite("ADMIN", owner, admins, "NEW_PEER", members))
        assertFalse(CommunityGroupToolPolicy.mayInvite(member, owner, admins, "NEW_PEER", members))
        assertFalse(CommunityGroupToolPolicy.mayInvite(owner, owner, admins, member, members))
    }

    @Test fun validatesToolPacketsAgainstCurrentMembership() {
        val poll = CommunityGroupToolPolicy.create(
            "poll-3", "123456", "POLL", "Lunch?", listOf("A", "B"),
            null, owner, 100L, CommunityAdminPolicy.Role.OWNER
        )!!
        assertNotNull(CommunityGroupToolPolicy.decode(CommunityGroupToolPolicy.encode(poll), members))
        assertNull(CommunityGroupToolPolicy.decode(CommunityGroupToolPolicy.encode(poll), setOf("ADMIN", member)))
    }
    @Test fun groupInvitationsAreBoundToAuthenticatedSenderAndLocalRecipient() {
        assertTrue(CommunityGroupToolPolicy.validInvite("123456", "Book club", owner, "ADMIN", "NEW_PEER", "admin", "new_peer", 100L))
        assertFalse(CommunityGroupToolPolicy.validInvite("123456", "Book club", owner, "ADMIN", "OTHER", "admin", "new_peer", 100L))
        assertFalse(CommunityGroupToolPolicy.validInvite("123456", "Book club", owner, "ADMIN", "NEW_PEER", "spoofed", "new_peer", 100L))
        assertFalse(CommunityGroupToolPolicy.validInvite("bad", "Book club", owner, "ADMIN", "NEW_PEER", "admin", "new_peer", 100L))
    }

}
