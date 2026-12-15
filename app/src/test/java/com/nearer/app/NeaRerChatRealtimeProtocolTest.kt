package com.nearer.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerChatRealtimeProtocolTest {
    @Test
    fun privateJoinIncludesMemberTokenAndTopic() {
        val frame = NeaRerChatRealtimeProtocol.joinFrame(
            "realtime:nearer-chat:conv_123",
            "member-access-token"
        )
        assertEquals("phx_join", frame.optString("event"))
        assertEquals("realtime:nearer-chat:conv_123", frame.optString("topic"))
        val config = frame.optJSONObject("payload")!!.optJSONObject("config")!!
        assertTrue(config.optBoolean("private"))
        assertEquals("member-access-token", frame.optJSONObject("payload")!!.optString("access_token"))
    }

    @Test
    fun heartbeatUsesPhoenixTopic() {
        val frame = NeaRerChatRealtimeProtocol.heartbeatFrame(9)
        assertEquals("heartbeat", frame.optString("event"))
        assertEquals("phoenix", frame.optString("topic"))
        assertEquals("9", frame.optString("ref"))
        assertFalse(frame.has("join_ref"))
    }

    @Test
    fun conversationBroadcastMustMatchExpectedConversationAndHaveMessageId() {
        val valid = JSONObject()
            .put("event", "broadcast")
            .put("payload", JSONObject()
                .put("event", "message_created")
                .put("payload", JSONObject()
                    .put("message_id", "msg_1")
                    .put("conversation_id", "conv_1")
                    .put("recipient_user_id", "user_1")))
        assertEquals(
            "msg_1",
            NeaRerChatRealtimeProtocol.messageCreatedPayload(valid, "conv_1", false)
                ?.optString("message_id")
        )
        assertNull(NeaRerChatRealtimeProtocol.messageCreatedPayload(valid, "conv_2", false))
        assertNull(NeaRerChatRealtimeProtocol.messageCreatedPayload(valid, "", false))
    }

    @Test
    fun inboxBroadcastMustMatchTheSignedInMember() {
        val frame = JSONObject()
            .put("event", "broadcast")
            .put("payload", JSONObject()
                .put("event", "message_created")
                .put("payload", JSONObject()
                    .put("message_id", "msg_1")
                    .put("conversation_id", "conv_1")
                    .put("recipient_user_id", "user_1")))
        assertEquals(
            "conv_1",
            NeaRerChatRealtimeProtocol.messageCreatedPayload(frame, "user_1", true)
                ?.optString("conversation_id")
        )
        assertNull(NeaRerChatRealtimeProtocol.messageCreatedPayload(frame, "user_2", true))
    }

    @Test
    fun ignoresTypingMalformedAndNonBroadcastFrames() {
        val typing = JSONObject()
            .put("event", "broadcast")
            .put("payload", JSONObject().put("event", "typing").put("payload", JSONObject()))
        assertNull(NeaRerChatRealtimeProtocol.messageCreatedPayload(typing, "conv_1", false))
        assertNull(NeaRerChatRealtimeProtocol.messageCreatedPayload(JSONObject(), "conv_1", false))
        val malformed = JSONObject()
            .put("event", "broadcast")
            .put("payload", JSONObject().put("event", "message_created").put("payload", JSONObject()))
        assertNull(NeaRerChatRealtimeProtocol.messageCreatedPayload(malformed, "conv_1", false))
    }

    @Test
    fun recognizesOnlySuccessfulJoinAcknowledgement() {
        val ok = JSONObject().put("event", "phx_reply").put("ref", "1")
            .put("payload", JSONObject().put("status", "ok"))
        val rejected = JSONObject().put("event", "phx_reply").put("ref", "1")
            .put("payload", JSONObject().put("status", "error"))
        assertTrue(NeaRerChatRealtimeProtocol.isJoinAccepted(ok))
        assertTrue(NeaRerChatRealtimeProtocol.isJoinRejected(rejected))
        assertFalse(NeaRerChatRealtimeProtocol.isJoinAccepted(rejected))
    }
}
