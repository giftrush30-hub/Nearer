package com.nearer.app

/**
 * The Home connection mode is the master gate for NeaRer online Chats.
 * Nearby chats remain the safe default whenever global Online mode is off.
 */
internal fun nearerChatsModeForGlobalSetting(onlineMode: Boolean, requestedMode: String): String =
    if (onlineMode && requestedMode == "Online") "Online" else "Nearby"
