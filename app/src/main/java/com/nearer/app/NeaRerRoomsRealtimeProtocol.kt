package com.nearer.app

import org.json.JSONObject

/** Pure builders/parser for Supabase Realtime protocol 1.0.0 text frames. */
internal object NeaRerRoomsRealtimeProtocol {
    fun joinFrame(topic: String, accessToken: String): JSONObject =
        JSONObject()
            .put("topic", topic)
            .put("event", "phx_join")
            .put("payload", JSONObject()
                .put("config", JSONObject()
                    .put("broadcast", JSONObject().put("ack", false).put("self", false))
                    .put("presence", JSONObject().put("enabled", false))
                    .put("private", true))
                .put("access_token", accessToken))
            .put("ref", "1")
            .put("join_ref", "1")

    fun heartbeatFrame(ref: Int): JSONObject =
        JSONObject()
            .put("topic", "phoenix")
            .put("event", "heartbeat")
            .put("payload", JSONObject())
            .put("ref", ref.toString())

    fun messageCreatedPayload(frame: JSONObject): JSONObject? {
        if (frame.optString("event") != "broadcast") return null
        val envelope = frame.optJSONObject("payload") ?: return null
        if (envelope.optString("event") != "message_created") return null
        return envelope.optJSONObject("payload")
    }
}
