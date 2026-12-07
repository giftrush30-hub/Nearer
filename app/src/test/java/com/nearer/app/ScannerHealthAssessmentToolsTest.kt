package com.nearer.app

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class ScannerHealthAssessmentToolsTest {
    @Test fun faceActionsRequireTheirOwnSignals() {
        assertEquals(ScannerActionState.READY, ScannerFaceActionCheck.evaluate(ScannerFaceAction.SMILE, ScannerFaceSignals(0f, smileProbability = 0.9f)))
        assertEquals(ScannerActionState.KEEP_GOING, ScannerFaceActionCheck.evaluate(ScannerFaceAction.SMILE, ScannerFaceSignals(0f, smileProbability = 0.2f)))
        assertEquals(ScannerActionState.READY, ScannerFaceActionCheck.evaluate(ScannerFaceAction.OPEN_MOUTH, ScannerFaceSignals(0f, mouthOpen = true)))
        assertEquals(ScannerActionState.KEEP_GOING, ScannerFaceActionCheck.evaluate(ScannerFaceAction.OPEN_MOUTH, ScannerFaceSignals(0f, mouthOpen = false)))
    }
    @Test fun eyeAndHeadActionsUseConservativeThresholds() {
        assertEquals(ScannerActionState.READY, ScannerFaceActionCheck.evaluate(ScannerFaceAction.CLOSE_EYES, ScannerFaceSignals(0f, leftEyeOpenProbability = 0.1f, rightEyeOpenProbability = 0.2f)))
        assertEquals(ScannerActionState.READY, ScannerFaceActionCheck.evaluate(ScannerFaceAction.TURN_RIGHT, ScannerFaceSignals(24f)))
        assertEquals(ScannerActionState.NEEDS_CLEARER_VIEW, ScannerFaceActionCheck.evaluate(ScannerFaceAction.LOOK_FORWARD, null))
    }
    @Test fun mouthGuidanceUsesLipContoursAndRejectsMissingData() {
        val upper = listOf(ScannerFacePoint(1f, 40f), ScannerFacePoint(2f, 41f), ScannerFacePoint(3f, 40f))
        val closedLower = listOf(ScannerFacePoint(1f, 42f), ScannerFacePoint(2f, 42f), ScannerFacePoint(3f, 42f))
        val openLower = listOf(ScannerFacePoint(1f, 52f), ScannerFacePoint(2f, 52f), ScannerFacePoint(3f, 52f))
        assertEquals(false, ScannerFaceMouthCheck.isOpen(upper, closedLower, 100f))
        assertEquals(true, ScannerFaceMouthCheck.isOpen(upper, openLower, 100f))
        assertNull(ScannerFaceMouthCheck.isOpen(null, openLower, 100f))
    }
    @Test fun rearPhotoGuidesCoverSensitiveCaptureTypes() {
        assertTrue(ScannerRearPhotoPurpose.SKIN.instruction.contains("filters"))
        assertTrue(ScannerRearPhotoPurpose.WOUND.instruction.contains("Do not touch"))
        assertTrue(ScannerRearPhotoPurpose.EYE.instruction.contains("flash"))
        assertTrue(ScannerRearPhotoPurpose.MOUTH.instruction.contains("comfortably"))
    }
    @Test fun breathingRateRejectsInvalidCounts() {
        assertEquals(20, ScannerBreathingTools.perMinute(10, 30))
        assertNull(ScannerBreathingTools.perMinute(0, 30))
        assertNull(ScannerBreathingTools.perMinute(3, 0))
    }
    @Test fun pulseEstimatorRejectsShortAndEstimatesCleanSyntheticSignal() {
        assertNull(ScannerPulseEstimator.estimate(List(100) { 100f }, 30f).beatsPerMinute)
        val samples = (0 until 900).map { i -> 100f + 2f * sin(2.0 * PI * 1.2 * i / 30.0).toFloat() }
        val estimate = ScannerPulseEstimator.estimate(samples, 30f)
        assertNotNull(estimate.beatsPerMinute)
        assertTrue(estimate.beatsPerMinute!! in 65..79)
        assertEquals(ScannerPulseQuality.ESTIMATE_ONLY, estimate.quality)
    }
    @Test fun pulseCaptureAlwaysStopsAtTimeOrSampleLimit() {
        assertFalse(ScannerPulseCapturePolicy.shouldFinish(14.9f, 500, false))
        assertTrue(ScannerPulseCapturePolicy.shouldFinish(25f, 700, false))
        assertTrue(ScannerPulseCapturePolicy.shouldFinish(20f, 1_500, false))
        assertTrue(ScannerPulseCapturePolicy.shouldFinish(16f, 500, true))
    }
    @Test fun audioCaptureGateRejectsVeryShortAndVeryLongRecordings() {
        assertFalse(ScannerHealthAudioRules.acceptableDuration(200))
        assertTrue(ScannerHealthAudioRules.acceptableDuration(5_000))
        assertFalse(ScannerHealthAudioRules.acceptableDuration(60_000))
    }
}
