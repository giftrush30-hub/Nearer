package com.nearer.app

import android.net.Uri

/** The origin is explicit so Chats can request attachments without owning transfer details. */
internal enum class ChatAttachmentOrigin {
    FILE_PICKER,
    VOICE_NOTE
}

/** A department-neutral request; the shared app transfer coordinator still owns the actual send. */
internal data class ChatAttachmentRequest(
    val uriStrings: List<String>,
    val origin: ChatAttachmentOrigin
) {
    fun normalizedUriStrings(): List<String> = uriStrings
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
}

/** Small boundary between the Chats composer and the app's one shared transfer pipeline. */
internal fun interface ChatAttachmentGateway {
    fun submit(request: ChatAttachmentRequest): Boolean
}

/** Adapter only: no transfer state, protocol, storage, retry or transport is owned here. */
internal class CallbackChatAttachmentGateway(
    private val submitUris: (List<Uri>) -> Unit
) : ChatAttachmentGateway {
    override fun submit(request: ChatAttachmentRequest): Boolean {
        val uris = request.normalizedUriStrings().mapNotNull { raw ->
            runCatching { Uri.parse(raw) }.getOrNull()
        }
        if (uris.isEmpty()) return false
        submitUris(uris)
        // Confirms hand-off to the shared transfer coordinator, not remote delivery.
        return true
    }
}
