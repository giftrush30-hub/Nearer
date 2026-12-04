package com.nearer.app

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import kotlin.math.ceil
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal data class StudioSampledMotionFrames(
    val frames: List<StudioGrayFrame>,
    val frameIntervalMs: Long
)

/**
 * Reads a short, evenly spaced set of small grayscale frames from a local video.
 * The source is never changed and each decoded bitmap is released immediately.
 */
internal object StudioMotionTrackFrameSampler {
    const val MAX_FRAMES = 128
    const val MAX_CLIP_DURATION_MS = 127_000L
    const val MAX_FRAME_DIMENSION = 160
    const val MIN_FRAME_INTERVAL_MS = 33L

    fun frameIntervalMs(durationMs: Long): Long {
        require(durationMs in 1_000L..MAX_CLIP_DURATION_MS) {
            "Motion tracking supports video sections from 1 second up to 2 minutes 7 seconds. Trim the clip first."
        }
        return ceil(durationMs.toDouble() / (MAX_FRAMES - 1).toDouble()).toLong().coerceAtLeast(MIN_FRAME_INTERVAL_MS)
    }

    fun frameCount(durationMs: Long): Int {
        val intervalMs = frameIntervalMs(durationMs)
        // The end of the selected trim is exclusive. If duration is an exact multiple
        // of the interval, do not decode a frame at sourceEndMs (the next clip boundary).
        return ceil(durationMs.toDouble() / intervalMs.toDouble()).toInt().coerceIn(2, MAX_FRAMES)
    }

    suspend fun sample(
        context: Context,
        uri: Uri,
        sourceStartMs: Long,
        sourceEndMs: Long
    ): StudioSampledMotionFrames {
        require(sourceStartMs >= 0L && sourceEndMs > sourceStartMs) {
            "Choose a valid part of the video to track."
        }
        val durationMs = sourceEndMs - sourceStartMs
        val intervalMs = frameIntervalMs(durationMs)
        val frameCount = frameCount(durationMs)
        val coroutineContext = currentCoroutineContext()
        val retriever = MediaMetadataRetriever()
        val frames = ArrayList<StudioGrayFrame>(frameCount)
        var targetWidth = 0
        var targetHeight = 0
        try {
            retriever.setDataSource(context, uri)
            repeat(frameCount) { index ->
                coroutineContext.ensureActive()
                val sourceTimeMs = Math.addExact(sourceStartMs, Math.multiplyExact(index.toLong(), intervalMs))
                val presentationTimeUs = Math.multiplyExact(sourceTimeMs, 1_000L)
                // Decode the first frame once to learn the video's displayed shape. On
                // Android 8.1+, ask the retriever to scale later frames during decoding,
                // rather than allocating a full-resolution bitmap for every sample.
                val bitmap = if (index > 0 && Build.VERSION.SDK_INT >= 27) {
                    retriever.getScaledFrameAtTime(
                        presentationTimeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST,
                        targetWidth,
                        targetHeight
                    ) ?: retriever.getFrameAtTime(presentationTimeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                } else {
                    retriever.getFrameAtTime(presentationTimeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                } ?: error("NeaRer could not read video frame ${index + 1}. Try another clip or trim a shorter part.")
                try {
                    if (index == 0) {
                        val scale = minOf(
                            1f,
                            MAX_FRAME_DIMENSION.toFloat() / bitmap.width,
                            MAX_FRAME_DIMENSION.toFloat() / bitmap.height
                        )
                        targetWidth = (bitmap.width * scale).toInt().coerceAtLeast(1)
                        targetHeight = (bitmap.height * scale).toInt().coerceAtLeast(1)
                        require(targetWidth > 8 && targetHeight > 8) {
                            "This video is too small for motion tracking. Use a clearer video."
                        }
                    }
                    val scaled = if (bitmap.width == targetWidth && bitmap.height == targetHeight) {
                        bitmap
                    } else {
                        Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
                    }
                    try {
                        val pixels = IntArray(targetWidth * targetHeight)
                        scaled.getPixels(pixels, 0, targetWidth, 0, 0, targetWidth, targetHeight)
                        val gray = ByteArray(pixels.size) { pixelIndex ->
                            val color = pixels[pixelIndex]
                            val red = (color shr 16) and 0xFF
                            val green = (color shr 8) and 0xFF
                            val blue = color and 0xFF
                            ((red * 77 + green * 150 + blue * 29) shr 8).toByte()
                        }
                        frames += StudioGrayFrame(targetWidth, targetHeight, gray)
                    } finally {
                        if (scaled !== bitmap) scaled.recycle()
                    }
                } finally {
                    bitmap.recycle()
                }
            }
        } finally {
            retriever.release()
        }
        require(frames.size >= 2) { "NeaRer needs at least two video frames to track movement." }
        return StudioSampledMotionFrames(frames, intervalMs)
    }
}
