package com.nearer.app

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri

/**
 * Resolves the timeline cadence from the first real video stream instead of assuming 30 fps.
 * Speed-adjusted clips use the same 60 fps cadence explicitly selected by the editor's Media3 path.
 */
internal object StudioMovieFrameRateResolver {
    const val DEFAULT_FRAME_RATE = 30

    fun resolve(
        context: Context,
        firstVideoUri: Uri?,
        hasSpeedAdjustedVideo: Boolean = false
    ): Int {
        if (hasSpeedAdjustedVideo) return 60
        if (firstVideoUri == null) return DEFAULT_FRAME_RATE
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, firstVideoUri, null)
            val sourceRate = (0 until extractor.trackCount)
                .asSequence()
                .map { extractor.getTrackFormat(it) }
                .firstOrNull { format ->
                    format.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
                }
                ?.let { format ->
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        format.getInteger(MediaFormat.KEY_FRAME_RATE)
                    } else null
                }
            normalize(sourceRate)
        } catch (_: Exception) {
            DEFAULT_FRAME_RATE
        } finally {
            runCatching { extractor.release() }
        }
    }

    fun normalize(frameRate: Int?): Int {
        val value = frameRate ?: return DEFAULT_FRAME_RATE
        if (value <= 0) return DEFAULT_FRAME_RATE
        return value.coerceIn(
            Studio3DAnimationExportPlan.MIN_FRAME_RATE,
            Studio3DAnimationExportPlan.MAX_FRAME_RATE
        )
    }
}
