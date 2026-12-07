package com.nearer.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommunityIngressPolicyTest {
    private val sender = "23456789ABCD"

    private fun packet(type: String, block: JSONObject.() -> Unit = {}): String =
        JSONObject().put("type", type).put("sender", "Ada").apply(block).toString()

    @Test fun acceptsCurrentGroupMessageFromAuthenticatedStablePeer() {
        assertTrue(CommunityIngressPolicy.isValid(
            packet("group_message") {
                put("code", "123456").put("id", "message-1").put("body", "Hello")
            }, sender
        ))
    }

    @Test fun rejectsGroupMessageWithoutAuthenticatedStablePeer() {
        assertFalse(CommunityIngressPolicy.isValid(
            packet("group_message") {
                put("code", "123456").put("id", "message-1").put("body", "Hello")
            }, ""
        ))
    }

    @Test fun rejectsSpoofedGroupCreationOwner() {
        assertFalse(CommunityIngressPolicy.isValid(
            packet("group_created") {
                put("code", "123456").put("name", "Builders").put("ownerPeerId", "ABCDEF")
            }, sender
        ))
    }

    @Test fun rejectsMalformedAndOversizedGroupMessages() {
        assertFalse(CommunityIngressPolicy.isValid(
            packet("group_message") {
                put("code", "12x456").put("id", "m").put("body", "Hello")
            }, sender
        ))
        assertFalse(CommunityIngressPolicy.isValid(
            packet("group_message") {
                put("code", "123456").put("id", "m").put("body", "x".repeat(1_501))
            }, sender
        ))
    }

    @Test fun validatesGroupReadReceiptAgainstAuthenticatedReaderAndBounds() {
        val now = System.currentTimeMillis()
        val valid = packet("group_read_receipt") {
            put("code", "123456")
            put("readerPeerId", sender)
            put("messageIds", JSONArray(listOf("message-1", "message-2")))
            put("readAt", now)
        }
        assertTrue(CommunityIngressPolicy.isValid(valid, sender))
        val spoofed = packet("group_read_receipt") {
            put("code", "123456")
            put("readerPeerId", "ABCDEF")
            put("messageIds", JSONArray(listOf("message-1")))
            put("readAt", now)
        }
        assertFalse(CommunityIngressPolicy.isValid(spoofed, sender))
        val duplicated = packet("group_read_receipt") {
            put("code", "123456")
            put("readerPeerId", sender)
            put("messageIds", JSONArray(listOf("message-1", "message-1")))
            put("readAt", now)
        }
        assertFalse(CommunityIngressPolicy.isValid(duplicated, sender))
    }

    @Test fun validatesOwnerAuthorizedGroupRemovalNoticeShape() {
        val valid = packet("group_removed") {
            put("code", "123456")
            put("ownerPeerId", sender)
            put("memberPeerId", "ABCDEF")
        }
        assertTrue(CommunityIngressPolicy.isValid(valid, sender))

        val spoofedOwner = packet("group_removed") {
            put("code", "123456")
            put("ownerPeerId", "ABCDEF")
            put("memberPeerId", "FEDCBA")
        }
        assertFalse(CommunityIngressPolicy.isValid(spoofedOwner, sender))

        val invalidCode = packet("group_removed") {
            put("code", "12x456")
            put("ownerPeerId", sender)
            put("memberPeerId", "ABCDEF")
        }
        assertFalse(CommunityIngressPolicy.isValid(invalidCode, sender))
    }

    @Test fun validatesRecipientBoundGroupInvitationsAndToolActions() {
        val invite = packet("group_invite") {
            put("code", "123456").put("name", "Book club")
                .put("ownerPeerId", sender).put("inviterPeerId", sender)
                .put("inviteePeerId", "ABCDEF").put("createdAtMillis", System.currentTimeMillis())
        }
        assertTrue(CommunityIngressPolicy.isValid(invite, sender))

        val tool = packet("group_tool") {
            put("code", "123456").put("tool", JSONObject().put("id", "poll-1"))
        }
        assertTrue(CommunityIngressPolicy.isValid(tool, sender))

        val vote = packet("group_tool_vote") {
            put("code", "123456").put("toolId", "poll-1").put("voterPeerId", sender).put("option", 1)
        }
        assertTrue(CommunityIngressPolicy.isValid(vote, sender))

        val rsvp = packet("group_tool_rsvp") {
            put("code", "123456").put("toolId", "event-1").put("rsvpPeerId", sender).put("answer", "maybe")
        }
        assertTrue(CommunityIngressPolicy.isValid(rsvp, sender))

        val close = packet("group_tool_close") {
            put("code", "123456").put("toolId", "event-1").put("actorPeerId", sender)
        }
        assertTrue(CommunityIngressPolicy.isValid(close, sender))
    }

    @Test fun validatesGroupMessageModerationAndAdminRemovalPackets() {
        val moderation = packet("group_message_delete") {
            put("code", "123456").put("messageId", "message-1").put("actorPeerId", sender)
        }
        assertTrue(CommunityIngressPolicy.isValid(moderation, sender))
        val removal = packet("group_member_removed") {
            put("code", "123456").put("ownerPeerId", "ABCDEF")
                .put("actorPeerId", sender).put("memberPeerId", "FEDCBA")
        }
        assertTrue(CommunityIngressPolicy.isValid(removal, sender))
        val spoofed = packet("group_member_removed") {
            put("code", "123456").put("ownerPeerId", "ABCDEF")
                .put("actorPeerId", "ABCDEF").put("memberPeerId", "FEDCBA")
        }
        assertFalse(CommunityIngressPolicy.isValid(spoofed, sender))
    }

    @Test fun rejectsUnknownAndOversizedPackets() {
        assertFalse(CommunityIngressPolicy.isValid(packet("admin_override"), sender))
        assertFalse(CommunityIngressPolicy.isValid("x".repeat(24 * 1024 + 1), sender))
    }

    @Test fun validatesBoundedRosterAndStableIds() {
        val good = packet("group_members") {
            put("code", "123456").put("ownerPeerId", sender)
            put("memberPeerIds", JSONArray(listOf(sender, "ABCDEF")))
            put("members", JSONArray(listOf("Ada", "Bo")))
        }
        assertTrue(CommunityIngressPolicy.isValid(good, sender))

        val bad = packet("group_members") {
            put("code", "123456").put("ownerPeerId", sender)
            put("memberPeerIds", JSONArray(listOf(sender, "not-an-id")))
            put("members", JSONArray(listOf("Ada", "Bo")))
        }
        assertFalse(CommunityIngressPolicy.isValid(bad, sender))
    }

    @Test fun rejectsDuplicateStablePeerIdsInGroupRoster() {
        val duplicate = packet("group_members") {
            put("code", "123456").put("ownerPeerId", sender)
            put("memberPeerIds", JSONArray(listOf(sender, "ABCDEF", "ABCDEF")))
            put("members", JSONArray(listOf("Ada", "Bo", "Bo")))
        }
        assertFalse(CommunityIngressPolicy.isValid(duplicate, sender))
    }

    @Test fun rejectsBlankAndOversizedGroupRosterNames() {
        val blankName = packet("group_members") {
            put("code", "123456").put("ownerPeerId", sender)
            put("memberPeerIds", JSONArray(listOf(sender, "ABCDEF")))
            put("members", JSONArray(listOf("Ada", " ")))
        }
        assertFalse(CommunityIngressPolicy.isValid(blankName, sender))

        val oversizedName = packet("group_members") {
            put("code", "123456").put("ownerPeerId", sender)
            put("memberPeerIds", JSONArray(listOf(sender, "ABCDEF")))
            put("members", JSONArray(listOf("Ada", "B".repeat(33))))
        }
        assertFalse(CommunityIngressPolicy.isValid(oversizedName, sender))
    }

    @Test fun permitsBoundedLegacySocketLudoButNotLegacyGroupMessages() {
        val invite = packet("ludo_invite") { put("matchId", "room-1") }
        assertTrue(CommunityIngressPolicy.isValid(invite, "", allowLegacySocketLudo = true))
        assertFalse(CommunityIngressPolicy.isValid(invite, ""))
        val group = packet("group_message") {
            put("code", "123456").put("id", "m").put("body", "Hello")
        }
        assertFalse(CommunityIngressPolicy.isValid(group, "", allowLegacySocketLudo = true))
    }

    @Test fun validatesLudoActionVocabularyAndRevision() {
        val valid = packet("ludo_action") {
            put("matchId", "room-1").put("action", "move").put("token", 2).put("revision", 4)
        }
        assertTrue(CommunityIngressPolicy.isValid(valid, sender))
        val invalid = packet("ludo_action") {
            put("matchId", "room-1").put("action", "delete").put("token", 99).put("revision", -1)
        }
        assertFalse(CommunityIngressPolicy.isValid(invalid, sender))
    }

    @Test fun rejectsLudoStateWithoutBoundedStateObject() {
        val invalid = packet("ludo_state") { put("matchId", "room-1").put("revision", 1) }
        assertFalse(CommunityIngressPolicy.isValid(invalid, sender))
    }
}
