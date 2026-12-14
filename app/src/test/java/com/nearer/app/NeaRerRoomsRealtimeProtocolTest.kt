package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject

class NeaRerRoomsRealtimeProtocolTest {
    @Test
    fun privateJoinFrameCarriesMemberJwtAndRoomTopic() {
        val frame = NeaRerRoomsRealtimeProtocol.joinFrame("realtime:nearer-room:room-123", "member-jwt")
        assertEquals("phx_join", frame.optString("event"))
        assertEquals("realtime:nearer-room:room-123", frame.optString("topic"))
        assertEquals("1", frame.optString("join_ref"))
        val payload = frame.optJSONObject("payload")!!
        assertEquals("member-jwt", payload.optString("access_token"))
        assertTrue(payload.optJSONObject("config")!!.optBoolean("private"))
        assertFalse(payload.optJSONObject("config")!!.optJSONObject("broadcast")!!.optBoolean("self"))
    }

    @Test
    fun heartbeatUsesPhoenixTopicAndNoChannelJoinReference() {
        val frame = NeaRerRoomsRealtimeProtocol.heartbeatFrame(7)
        assertEquals("heartbeat", frame.optString("event"))
        assertEquals("phoenix", frame.optString("topic"))
        assertEquals("7", frame.optString("ref"))
        assertFalse(frame.has("join_ref"))
    }

    @Test
    fun onlyPersistedMessageCreatedBroadcastsArePassedToTheUi() {
        val message = JSONObject()
            .put("id", "message-1")
            .put("room_id", "room-123")
            .put("body", "Hello room")
        val broadcast = JSONObject()
            .put("event", "broadcast")
            .put("payload", JSONObject().put("event", "message_created").put("payload", message))
        assertEquals(
            "message-1",
            NeaRerRoomsRealtimeProtocol.messageCreatedPayload(broadcast, "room-123")?.optString("id")
        )
        assertNull(NeaRerRoomsRealtimeProtocol.messageCreatedPayload(broadcast, "another-room"))

        val missingId = JSONObject()
            .put("event", "broadcast")
            .put("payload", JSONObject().put("event", "message_created")
                .put("payload", JSONObject().put("room_id", "room-123")))
        assertNull(NeaRerRoomsRealtimeProtocol.messageCreatedPayload(missingId, "room-123"))

        val typing = JSONObject()
            .put("event", "broadcast")
            .put("payload", JSONObject().put("event", "typing").put("payload", JSONObject()))
        assertNull(NeaRerRoomsRealtimeProtocol.messageCreatedPayload(typing, "room-123"))
        assertNull(NeaRerRoomsRealtimeProtocol.messageCreatedPayload(JSONObject().put("event", "phx_reply"), "room-123"))
        assertNull(NeaRerRoomsRealtimeProtocol.messageCreatedPayload(broadcast, ""))
    }
}
