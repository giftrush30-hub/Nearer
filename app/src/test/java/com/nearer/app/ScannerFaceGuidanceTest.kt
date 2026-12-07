package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ScannerFaceGuidanceTest {
    @Test fun asksUserToEnterFrameWhenNoFaceIsDetected() {
        assertEquals("Move into the camera view", ScannerFaceGuidance.message(0))
    }

    @Test fun asksForOnePersonWhenMultipleFacesAreVisible() {
        assertEquals("Only one person should be in view", ScannerFaceGuidance.message(2))
    }

    @Test fun guidesHeadBackToCamera() {
        assertEquals("Look gently towards the camera", ScannerFaceGuidance.message(1, headYawDegrees = 20f))
    }

    @Test fun guidesEyesOpenWithoutCallingItAHealthResult() {
        assertEquals("Open both eyes normally", ScannerFaceGuidance.message(1, leftEyeOpenProbability = 0.2f, rightEyeOpenProbability = 0.9f))
    }

    @Test fun confirmsBasicFramingOnly() {
        assertEquals("Face detected · hold comfortably still", ScannerFaceGuidance.message(1))
    }
}
