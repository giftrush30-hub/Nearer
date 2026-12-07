package com.nearer.app

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMovieSceneParityPolicyTest {
    private fun emptyGlb(): ByteArray {
        val json = """{"asset":{"version":"2.0"}}"""
        val bytes = json.toByteArray(Charsets.UTF_8)
        val padded = (bytes.size + 3) / 4 * 4
        val total = 20 + padded
        return ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x46546C67).putInt(2).putInt(total)
            putInt(padded).putInt(0x4E4F534A).put(bytes)
            repeat(padded - bytes.size) { put(0x20) }
        }.array()
    }

    private fun scene(opacity: Float = 1f) = StudioFilamentMovieScene(
        durationMs = 5_000L,
        frameRate = 30,
        actors = listOf(
            StudioFilamentMovieActor(
                actorId = "actor-a", glbBytes = emptyGlb(), zIndex = 0,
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
