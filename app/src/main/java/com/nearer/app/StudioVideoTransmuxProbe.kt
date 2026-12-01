package com.nearer.app

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri

/** Reads only local container/codec metadata; no media frames are decoded. */
internal object StudioVideoTransmuxProbe {
    fun inspect(context: Context, uri: Uri): StudioVideoTrackSignature? = runCatching {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            val format = (0 until extractor.trackCount)
                .map { extractor.getTrackFormat(it) }
                .firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true }
                ?: return null
            fun integer(key: String, fallback: Int = -1): Int =
                if (format.containsKey(key)) format.getInteger(key) else fallback
            fun bufferHash(key: String): Int {
                val buffer = format.getByteBuffer(key)?.duplicate() ?: return 0
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                return bytes.contentHashCode()
            }
            StudioVideoTrackSignature(
                mimeType = format.getString(MediaFormat.KEY_MIME) ?: return null,
                width = integer(MediaFormat.KEY_WIDTH, 0),
                height = integer(MediaFormat.KEY_HEIGHT, 0),
                frameRate = integer("frame-rate"),
                rotationDegrees = integer("rotation-degrees", 0),
                profile = integer("profile"),
                level = integer("level"),
                colorStandard = integer("color-standard"),
                colorTransfer = integer("color-transfer"),
                colorRange = integer("color-range"),
                codecData0Hash = bufferHash("csd-0"),
                codecData1Hash = bufferHash("csd-1")
            ).takeIf { it.width > 0 && it.height > 0 }
        } finally {
            extractor.release()
        }
    }.getOrNull()
}
