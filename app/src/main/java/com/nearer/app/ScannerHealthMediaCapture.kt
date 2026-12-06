package com.nearer.app

import android.content.Context
import android.media.MediaRecorder
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * CameraX RGBA frame sampler for fingertip PPG research.
 * Caller must cover the rear camera lens gently with a fingertip, enable torch only when supported,
 * and stop immediately if the flash becomes uncomfortable. No image frames are retained.
 */
internal class ScannerPulseFrameAnalyzer(
    private val onEstimate: (ScannerPulseEstimate) -> Unit,
    private val targetSeconds: Int = 15
) : ImageAnalysis.Analyzer {
    private val samples = ArrayList<Float>()
    private var firstTimestamp = 0L
    private var lastEstimateAt = 0L
    private val finished = AtomicBoolean(false)

    companion object {
        fun createAnalysisUseCase(): ImageAnalysis = ImageAnalysis.Builder()
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
    }

    @Synchronized
    override fun analyze(image: ImageProxy) {
        try {
            if (finished.get() || image.planes.isEmpty()) return
            val plane = image.planes[0]
            val buffer = plane.buffer.duplicate()
            val meanRed = meanRed(buffer, image.width, image.height, plane.rowStride, plane.pixelStride)
            if (!meanRed.isFinite()) return
            if (firstTimestamp == 0L) firstTimestamp = image.imageInfo.timestamp
            if (samples.size >= ScannerPulseCapturePolicy.MAX_SAMPLES) {
                finished.set(true)
                return
            }
            samples += meanRed
            val elapsedNs = image.imageInfo.timestamp - firstTimestamp
            val elapsedSeconds = elapsedNs / 1_000_000_000f
            val shouldEvaluate = elapsedSeconds >= targetSeconds &&
                (elapsedNs - lastEstimateAt >= 2_000_000_000L ||
                    elapsedSeconds >= ScannerPulseCapturePolicy.MAX_CAPTURE_SECONDS)
            if (shouldEvaluate) {
                lastEstimateAt = elapsedNs
                val fps = (samples.size / elapsedSeconds).coerceIn(1f, 60f)
                val result = ScannerPulseEstimator.estimate(samples.toList(), fps)
                onEstimate(result)
                if (ScannerPulseCapturePolicy.shouldFinish(elapsedSeconds, samples.size, result.beatsPerMinute != null)) {
                    finished.set(true)
                }
            } else if (ScannerPulseCapturePolicy.shouldFinish(elapsedSeconds, samples.size, false)) {
                finished.set(true)
                onEstimate(ScannerPulseEstimator.estimate(samples.toList(), (samples.size / elapsedSeconds).coerceIn(1f, 60f)))
            }
        } finally {
            image.close()
        }
    }

    @Synchronized
    fun reset() {
        samples.clear()
        firstTimestamp = 0L
        lastEstimateAt = 0L
        finished.set(false)
    }

    private fun meanRed(buffer: ByteBuffer, width: Int, height: Int, rowStride: Int, pixelStride: Int): Float {
        var total = 0L
        var count = 0
        val limit = buffer.limit()
        val stepX = (width / 48).coerceAtLeast(1)
        val stepY = (height / 48).coerceAtLeast(1)
        for (y in 0 until height step stepY) {
            for (x in 0 until width step stepX) {
                val index = y * rowStride + x * pixelStride
                if (index >= 0 && index < limit) {
                    total += buffer.get(index).toInt() and 0xff
                    count++
                }
            }
        }
        return if (count == 0) Float.NaN else total.toFloat() / count
    }
}

/**
 * Short cough/voice recordings remain in cache by default. The UI must ask for microphone permission
 * and explain the purpose before start; finish(keep=true) is the explicit user keep action.
 */
internal class ScannerHealthAudioRecorder(private val context: Context, private val onMaximumDurationReached: () -> Unit = {}) {
    private var recorder: MediaRecorder? = null
    private var output: File? = null
    @Volatile private var maximumDurationReached = false

    fun start(label: String): Boolean {
        if (recorder != null) return false
        val safeLabel = label.lowercase().filter { it.isLetterOrDigit() }.take(16).ifBlank { "health" }
        val file = File(context.cacheDir, "nearer-$safeLabel-${System.nanoTime()}.m4a")
        return runCatching {
            val mediaRecorder = MediaRecorder()
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mediaRecorder.setAudioEncodingBitRate(96_000)
            mediaRecorder.setAudioSamplingRate(44_100)
            mediaRecorder.setMaxDuration(20_000)
            mediaRecorder.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                    maximumDurationReached = true
                    onMaximumDurationReached()
                }
            }
            mediaRecorder.setOutputFile(file.absolutePath)
            mediaRecorder.prepare()
            mediaRecorder.start()
            recorder = mediaRecorder
            output = file
            true
        }.getOrElse {
            file.delete()
            recorder?.release()
            recorder = null
            output = null
            false
        }
    }

    /** Returns the cache file only after explicit keep=true; otherwise deletes it. */
    fun finish(keep: Boolean): File? {
        val active = recorder ?: return null
        val file = output
        val stoppedNormally = runCatching { active.stop(); true }.getOrDefault(false)
        val valid = stoppedNormally || maximumDurationReached
        active.reset()
        active.release()
        recorder = null
        output = null
        maximumDurationReached = false
        if (!valid || !keep || file == null || !file.exists() || file.length() == 0L) {
            file?.delete()
            return null
        }
        return file
    }

    fun cancel() { finish(keep = false) }
}
