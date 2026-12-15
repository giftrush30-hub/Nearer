package com.nearer.app

import org.json.JSONObject

/** Pure helpers for the Supabase Realtime 1.0.0 private-channel text protocol. */
internal object NeaRerChatRealtimeProtocol {
    const val MESSAGE_CREATED = "message_created"

    fun joinFrame(topic: String, accessToken: String): JSONObject =
        JSONObject()
            .put("topic", topic)
            .put("event", "phx_join")
            .put(
                "payload",
                JSONObject()
                    .put(
                        "config",
                        JSONObject()
                            .put("broadcast", JSONObject().put("ack", false).put("self", false))
                            .put("presence", JSONObject().put("enabled", false))
                            .put("private", true)
                    )
                    .put("access_token", accessToken)
            )
            .put("ref", "1")
            .put("join_ref", "1")

    fun heartbeatFrame(ref: Int): JSONObject =
        JSONObject()
            .put("topic", "phoenix")
            .put("event", "heartbeat")
            .put("payload", JSONObject())
            .put("ref", ref.toString())

    fun messageCreatedPayload(frame: JSONObject, expectedId: String, inbox: Boolean): JSONObject? {
        if (expectedId.isBlank() || frame.optString("event") != "broadcast") return null
        val envelope = frame.optJSONObject("payload") ?: return null
        if (envelope.optString("event") != MESSAGE_CREATED) return null
        val payload = envelope.optJSONObject("payload") ?: return null
        if (payload.optString("message_id").isBlank()) return null
        if (payload.optString("conversation_id").isBlank()) return null
        val ownerField = if (inbox) "recipient_user_id" else "conversation_id"
        if (payload.optString(ownerField) != expectedId) return null
        return payload
    }

    fun isJoinAccepted(frame: JSONObject): Boolean {
        if (frame.optString("event") != "phx_reply" || frame.optString("ref") != "1") return false
        return frame.optJSONObject("payload")?.optString("status") == "ok"
    }

    fun isJoinRejected(frame: JSONObject): Boolean =
        frame.optString("event") == "phx_reply" &&
            frame.optString("ref") == "1" &&
            frame.optJSONObject("payload")?.optString("status") == "error"
}
