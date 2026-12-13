package com.nearer.app

/**
 * The activity's main content column may provide vertical scrolling only to
 * destinations whose content does not own a vertical scroll container.
 *
 * Independently scrolling screens must be measured with finite height
 * constraints; wrapping them in the activity's verticalScroll would measure
 * their inner scrollable with an infinite maximum height and crash Compose.
 */
internal object MainContentScrollPolicy {
    private val independentlyScrollableDestinations = setOf(
        "Share",
        "Share Hub",
        "Studio",
        "Academy",
        "Library",
        "Business Center",
        "Movies",
        "File Hub",
        "Chats",
        "Scanner",
        "Backup & Restore",
        "People"
    )

    fun shouldUseParentVerticalScroll(selectedTab: String): Boolean =
        selectedTab !in independentlyScrollableDestinations
}
