package com.nearer.app

import kotlin.math.abs

/**
 * Non-medical camera framing feedback. These values describe face visibility and pose only.
 */
internal object ScannerFaceGuidance {
    fun message(
        faceCount: Int,
        headYawDegrees: Float = 0f,
        leftEyeOpenProbability: Float? = null,
        rightEyeOpenProbability: Float? = null
    ): String = when {
        faceCount <= 0 -> "Move into the camera view"
        faceCount > 1 -> "Only one person should be in view"
        abs(headYawDegrees) > 15f -> "Look gently towards the camera"
        leftEyeOpenProbability?.let { it < 0.35f } == true ||
            rightEyeOpenProbability?.let { it < 0.35f } == true -> "Open both eyes normally"
        else -> "Face detected · hold comfortably still"
    }
}
