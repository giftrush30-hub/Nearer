package com.nearer.app

/**
 * Reconciles the persisted chat snapshot with messages that became live while
 * restoration was in progress. Restored order is retained; live entries win
 * for matching IDs and newly-arrived live messages are appended.
 */
internal object ChatHistoryRestorePolicy {
    fun merge(
        restored: List<ChatMessage>,
        live: List<ChatMessage>,
        limit: Int = ChatHistoryPolicy.MAX_MESSAGES
    ): List<ChatMessage> {
        require(limit >= 0) { "Chat history limit cannot be negative" }
        val byId = LinkedHashMap<String, ChatMessage>()
        restored.forEach { message -> byId[message.id] = message }
        live.forEach { message -> byId[message.id] = message }
        return byId.values.toList().takeLast(limit)
    }
}


/**
 * Reads a persisted JSON array one object at a time and retains only its newest
 * entries. Unlike JSONArray(snapshot), this never builds a second in-memory
 * tree containing the entire chat history.
 */
internal object ChatHistorySnapshotReader {
    fun readNewestObjects(snapshot: String, limit: Int = ChatHistoryPolicy.MAX_MESSAGES): List<org.json.JSONObject> {
        require(limit >= 0) { "Chat history limit cannot be negative" }
        val reader = org.json.JSONTokener(snapshot)
        if (reader.nextClean() != '[') throw org.json.JSONException("Chat history must be a JSON array")

        val newest = java.util.ArrayDeque<org.json.JSONObject>(limit.coerceAtLeast(1))
        var first = true
        while (true) {
            val separator = reader.nextClean()
            if (separator == ']') break
            if (first) {
                reader.back()
            } else {
                if (separator != ',') throw org.json.JSONException("Expected a comma between chat messages")
                val valueStart = reader.nextClean()
                if (valueStart == ']') throw org.json.JSONException("Trailing comma in chat history")
                reader.back()
            }

            val item = reader.nextValue() as? org.json.JSONObject
                ?: throw org.json.JSONException("Chat history entries must be objects")
            if (limit > 0) {
                if (newest.size == limit) newest.removeFirst()
                newest.addLast(item)
            }
            first = false
        }
        if (reader.nextClean().code != 0) throw org.json.JSONException("Unexpected data after chat history")
        return newest.toList()
    }
}
