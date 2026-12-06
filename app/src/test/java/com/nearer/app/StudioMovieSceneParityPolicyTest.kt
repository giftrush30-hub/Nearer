package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMovieSceneParityPolicyTest {
    private fun scene(opacity: Float = 1f) = StudioFilamentMovieScene(
        durationMs = 5_000L,
        frameRate = 30,
        actors = listOf(
            StudioFilamentMovieActor(
                actorId = "actor-a", glbBytes = byteArrayOf(1, 2, 3), zIndex = 0,
                timelineStartMs = 500L, timelineEndMs = 4_000L,
                opacity = opacity, blendMode = StudioVisualBlendMode.SCREEN
            )
        )
    )

    @Test fun matchingPreviewAndExportSettingsPass() {
        val preview = StudioMovieSceneParityPolicy.fingerprint(scene())
        assertTrue(StudioMovieSceneParityPolicy.validate(preview, scene()).isEmpty())
    }

    @Test fun changedActorAppearanceIsDetected() {
        val preview = StudioMovieSceneParityPolicy.fingerprint(scene())
        assertEquals(1, StudioMovieSceneParityPolicy.validate(preview, scene(0.5f)).size)
    }

    @Test fun absentPreviewFingerprintDoesNotBlockExport() {
        assertTrue(StudioMovieSceneParityPolicy.validate(null, scene()).isEmpty())
    }
}
