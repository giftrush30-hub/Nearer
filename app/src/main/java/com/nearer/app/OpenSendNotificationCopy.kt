package com.nearer.app

/**
 * Copy for the persistent Android notification that represents the lifetime
 * of the temporary download page, not byte-level transfer progress.
 */
internal object OpenSendNotificationCopy {
    data class Copy(val title: String, val content: String)

    val preparing = Copy(
        title = "Preparing NeaRer Share",
        content = "Setting up your temporary Wi-Fi download page. No files are transferring yet."
    )

    val ready = Copy(
        title = "NeaRer Share is ready",
        content = "Your download page is active. A transfer starts only when someone downloads a file."
    )
}
