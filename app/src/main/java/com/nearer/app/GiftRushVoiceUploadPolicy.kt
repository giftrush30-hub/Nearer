package com.nearer.app

/** Mirrors the accepted audio MIME types and size limit of GiftRush private chat storage. */
internal object GiftRushVoiceUploadPolicy {
    const val MAX_UPLOAD_BYTES = 15L * 1024L * 1024L

    fun mimeTypeFor(extension: String): String? = when (extension.trim().trimStart('.').lowercase()) {
        "m4a", "mp4" -> "audio/mp4"
        "ogg", "opus" -> "audio/ogg"
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "webm" -> "audio/webm"
        else -> null
    }

    fun acceptsByteCount(byteCount: Long): Boolean =
        byteCount in 1L..MAX_UPLOAD_BYTES
}
