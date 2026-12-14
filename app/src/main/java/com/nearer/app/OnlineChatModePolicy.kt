package com.nearer.app

/**
 * The Home connection mode is the master gate for GiftRush-backed Chats.
 * Nearby chats remain the safe default whenever global Online mode is off.
 */
internal fun nearerChatsModeForGlobalSetting(onlineMode: Boolean, requestedMode: String): String =
    if (onlineMode && requestedMode == "Online") "Online" else "Nearby"

/** The Home switch chooses the matching default route whenever its value changes. */
internal fun nearerChatsDefaultModeForGlobalSetting(onlineMode: Boolean): String =
    if (onlineMode) "Online" else "Nearby"
