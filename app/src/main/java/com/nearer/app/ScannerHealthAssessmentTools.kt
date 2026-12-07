package com.nearer.app

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

internal enum class ScannerFaceAction { LOOK_FORWARD, TURN_LEFT, TURN_RIGHT, SMILE, OPEN_EYES, CLOSE_EYES, OPEN_MOUTH }
internal data class ScannerFaceSignals(
    val yawDegrees: Float,
    val smileProbability: Float? = null,
    val leftEyeOpenProbability: Float? = null,
    val rightEyeOpenProbability: Float? = null,
    val mouthOpen: Boolean? = null
)
internal enum class ScannerActionState { READY, KEEP_GOING, NOT_DETECTED, NEEDS_CLEARER_VIEW }

internal object ScannerFaceActionCheck {
    fun evaluate(action: ScannerFaceAction, signal: ScannerFaceSignals?): ScannerActionState {
        if (signal == null) return ScannerActionState.NEEDS_CLEARER_VIEW
        return when (action) {
            ScannerFaceAction.LOOK_FORWARD -> if (abs(signal.yawDegrees) <= 12f) ScannerActionState.READY else ScannerActionState.KEEP_GOING
            ScannerFaceAction.TURN_LEFT -> if (signal.yawDegrees <= -18f) ScannerActionState.READY else ScannerActionState.KEEP_GOING
            ScannerFaceAction.TURN_RIGHT -> if (signal.yawDegrees >= 18f) ScannerActionState.READY else ScannerActionState.KEEP_GOING
            ScannerFaceAction.SMILE -> signal.smileProbability?.let { if (it >= 0.70f) ScannerActionState.READY else ScannerActionState.KEEP_GOING } ?: ScannerActionState.NEEDS_CLEARER_VIEW
            ScannerFaceAction.OPEN_EYES -> {
                val l = signal.leftEyeOpenProbability; val r = signal.rightEyeOpenProbability
                if (l == null || r == null) ScannerActionState.NEEDS_CLEARER_VIEW
                else if (l >= 0.65f && r >= 0.65f) ScannerActionState.READY else ScannerActionState.KEEP_GOING
            }
            ScannerFaceAction.CLOSE_EYES -> {
                val l = signal.leftEyeOpenProbability; val r = signal.rightEyeOpenProbability
                if (l == null || r == null) ScannerActionState.NEEDS_CLEARER_VIEW
                else if (l <= 0.25f && r <= 0.25f) ScannerActionState.READY else ScannerActionState.KEEP_GOING
            }
            ScannerFaceAction.OPEN_MOUTH -> signal.mouthOpen?.let { if (it) ScannerActionState.READY else ScannerActionState.KEEP_GOING } ?: ScannerActionState.NEEDS_CLEARER_VIEW
        }
    }
}

internal enum class ScannerRearPhotoPurpose(val title: String, val instruction: String) {
    SKIN("Skin photo", "Use bright, even light. Keep the camera steady and include the whole area. Do not use filters."),
    WOUND("Wound photo", "Do not touch or press the wound. Photograph from a comfortable distance. Seek urgent care for severe bleeding or rapidly worsening symptoms."),
    EYE("Eye appearance", "Photograph only the visible white of the eye in even light. Do not shine the flash directly into the eye."),
    MOUTH("Mouth appearance", "Open your mouth comfortably. Do not force it or touch a sore area. Stop if uncomfortable.")
}

internal object ScannerBreathingTools {
    fun perMinute(breaths: Int, durationSeconds: Int): Int? {
        if (breaths < 0 || durationSeconds !in 10..300 || breaths == 0) return null
        return (breaths * 60.0 / durationSeconds).toInt().coerceIn(1, 120)
    }
}

internal data class ScannerPulseEstimate(val beatsPerMinute: Int?, val quality: ScannerPulseQuality, val sampleCount: Int)
internal enum class ScannerPulseQuality { TOO_SHORT, TOO_NOISY, POOR_SIGNAL, ESTIMATE_ONLY }

/** Experimental fingertip camera PPG estimator. Input is one mean red-channel sample per frame. */
internal object ScannerPulseEstimator {
    fun estimate(redSamples: List<Float>, framesPerSecond: Float): ScannerPulseEstimate {
        if (redSamples.size < 300 || framesPerSecond !in 10f..60f)
            return ScannerPulseEstimate(null, ScannerPulseQuality.TOO_SHORT, redSamples.size)
        val clean = redSamples.filter { it.isFinite() }
        if (clean.size < 300) return ScannerPulseEstimate(null, ScannerPulseQuality.POOR_SIGNAL, redSamples.size)
        val mean = clean.average().toFloat()
        val centered = clean.map { it - mean }
        val rms = sqrt(centered.map { it * it }.average()).toFloat()
        val relative = rms / max(1f, abs(mean))
        if (relative < 0.0015f || relative > 0.20f)
            return ScannerPulseEstimate(null, ScannerPulseQuality.POOR_SIGNAL, redSamples.size)
        val radius = max(1, (framesPerSecond / 8f).toInt())
        val smoothed = centered.indices.map { i ->
            val from = max(0, i - radius); val to = min(centered.lastIndex, i + radius)
            centered.subList(from, to + 1).average().toFloat()
        }
        val threshold = smoothed.map { abs(it) }.average().toFloat() * 0.35f
        val minGap = (framesPerSecond * 60f / 180f).toInt().coerceAtLeast(1)
        val maxGap = (framesPerSecond * 60f / 40f).toInt().coerceAtLeast(minGap + 1)
        val peaks = mutableListOf<Int>()
        for (i in 1 until smoothed.lastIndex) {
            if (smoothed[i] > threshold && smoothed[i] >= smoothed[i - 1] && smoothed[i] > smoothed[i + 1]) {
                if (peaks.isEmpty() || i - peaks.last() >= minGap) peaks += i
            }
        }
        if (peaks.size < 4) return ScannerPulseEstimate(null, ScannerPulseQuality.TOO_NOISY, redSamples.size)
        val gaps = peaks.zipWithNext { a, b -> b - a }.filter { it in minGap..maxGap }
        if (gaps.size < 3) return ScannerPulseEstimate(null, ScannerPulseQuality.TOO_NOISY, redSamples.size)
        val sorted = gaps.sorted()
        val bpm = (framesPerSecond * 60f / sorted[sorted.size / 2]).toInt()
        if (bpm !in 40..180) return ScannerPulseEstimate(null, ScannerPulseQuality.TOO_NOISY, redSamples.size)
        return ScannerPulseEstimate(bpm, ScannerPulseQuality.ESTIMATE_ONLY, redSamples.size)
    }
}

internal object ScannerHealthAudioRules {
    fun acceptableDuration(durationMillis: Long, minimumMillis: Long = 1_000L, maximumMillis: Long = 20_000L): Boolean =
        durationMillis in minimumMillis..maximumMillis
    fun recordingNotice(kind: String): String =
        "$kind recording is saved only when you choose to keep it. Sound alone cannot diagnose an illness."
}


/** Hard bounds for the experimental camera pulse capture; bad signals must never record forever. */
internal object ScannerPulseCapturePolicy {
    const val MIN_ANALYSIS_SECONDS = 15f
    const val MAX_CAPTURE_SECONDS = 25f
    const val MAX_SAMPLES = 1_500

    fun shouldFinish(elapsedSeconds: Float, sampleCount: Int, hasEstimate: Boolean): Boolean =
        hasEstimate || elapsedSeconds >= MAX_CAPTURE_SECONDS || sampleCount >= MAX_SAMPLES
}


internal data class ScannerFacePoint(val x: Float, val y: Float)

/** Conservative geometric cue for live guidance only; not a medical or identity measurement. */
internal object ScannerFaceMouthCheck {
    fun isOpen(upperLipTop: List<ScannerFacePoint>?, lowerLipBottom: List<ScannerFacePoint>?, faceHeight: Float): Boolean? {
        if (upperLipTop == null || lowerLipBottom == null || upperLipTop.size < 3 ||
            lowerLipBottom.size < 3 || !faceHeight.isFinite() || faceHeight <= 0f
        ) return null
        val upperY = upperLipTop.map { it.y }.average().toFloat()
        val lowerY = lowerLipBottom.map { it.y }.average().toFloat()
        if (!upperY.isFinite() || !lowerY.isFinite()) return null
        return (lowerY - upperY) / faceHeight >= 0.04f
    }
}
