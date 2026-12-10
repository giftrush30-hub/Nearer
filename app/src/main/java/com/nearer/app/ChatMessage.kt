package com.nearer.app

/** Shared message model used by the activity and Chats UI. */
internal data class ChatMessage(
    val id: String,
    val body: String,
    val outgoing: Boolean,
    val delivery: String,
    val timestamp: Long = System.currentTimeMillis(),
    val conversationId: String = "",
    val conversationName: String = "",
    val replyToMessageId: String? = null,
    val replyToPreview: String? = null,
    val replyToSender: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val editVersion: Int = 0,
    val editedAt: Long = 0L,
    val readAt: Long = 0L,
    val readReceiptSentAt: Long = 0L,
    val deletedForEveryone: Boolean = false,
    val deletedAt: Long = 0L
)
