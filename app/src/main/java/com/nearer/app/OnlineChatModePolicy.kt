package com.nearer.app

/**
 * Chats and Home share one persisted app-wide connection mode.
 * Selecting a route in Chats updates the same global Online setting used by Home.
 */
internal fun nearerGlobalOnlineModeForChatsSelection(requestedMode: String): Boolean =
    requestedMode == "Online"

/** The default Chats route is always derived from the global Home setting. */
internal fun nearerChatsDefaultModeForGlobalSetting(onlineMode: Boolean): String =
    if (onlineMode) "Online" else "Nearby"
