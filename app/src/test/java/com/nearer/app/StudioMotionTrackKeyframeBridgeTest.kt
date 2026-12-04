package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMotionTrackKeyframeBridgeTest {
    private fun point(frame: Int, x: Float, y: Float, tracked: Boolean = true) =
        StudioTrackedPoint(frame, x, y, 0.95f, tracked)

    @Test fun movesOnlyTheChosenWarpPointAndKeepsOtherPoints() {
        val moving = StudioMeshWarpPin("subject", 0.2f, 0.3f, 0.05f, 0f, 0.2f)
        val fixed = StudioMeshWarpPin("background", 0.8f, 0.7f, 0f, 0f, 0.1f)
        val track = StudioMotionTrack(listOf(point(0, 0.25f, 0.35f), point(1, 0.4f, 0.5f)), null)

        val result = StudioMotionTrackKeyframeBridge.createKeyframes(
            listOf(moving, fixed), "subject", track, frameIntervalMs = 40L
        )

        assertEquals(listOf(0L, 40L), result.map { it.timeMs })
        assertEquals(0.25f, result.first().pins[0].centerX, 0.0001f)
        assertEquals(0.4f, result.last().pins[0].centerX, 0.0001f)
        assertEquals(fixed, result.first().pins[1])
        assertEquals(fixed, result.last().pins[1])
        assertTrue(StudioMeshWarpKeyframePlanner.validate(listOf(moving, fixed), result).isEmpty())
    }

    @Test fun refusesPartialTracksInsteadOfCreatingMisleadingAnimation() {
        val pin = StudioMeshWarpPin("subject", 0.5f, 0.5f, 0f, 0f, 0.2f)
        val partial = StudioMotionTrack(listOf(point(0, 0.5f, 0.5f), point(1, 0.6f, 0.5f, false)), 1)

        assertTrue(runCatching {
            StudioMotionTrackKeyframeBridge.createKeyframes(listOf(pin), "subject", partial, 33L)
        }.exceptionOrNull()?.message?.contains("full clip") == true)
    }

    @Test fun rejectsMissingPinAndOutOfOrderFrames() {
        val pin = StudioMeshWarpPin("subject", 0.5f, 0.5f, 0f, 0f, 0.2f)
        val track = StudioMotionTrack(listOf(point(0, 0.5f, 0.5f), point(2, 0.6f, 0.5f)), null)

        assertTrue(runCatching {
            StudioMotionTrackKeyframeBridge.createKeyframes(listOf(pin), "missing", track, 33L)
        }.isFailure)
        assertTrue(runCatching {
            StudioMotionTrackKeyframeBridge.createKeyframes(listOf(pin), "subject", track, 33L)
        }.exceptionOrNull()?.message?.contains("in order") == true)
    }

    @Test fun samplesLongTracksEvenlyAndKeepsBothEnds() {
        val pin = StudioMeshWarpPin("subject", 0.5f, 0.5f, 0f, 0f, 0.2f)
        val points = (0 until 300).map { index ->
            point(index, index / 299f, 0.5f)
        }
        val result = StudioMotionTrackKeyframeBridge.createKeyframes(
            listOf(pin), "subject", StudioMotionTrack(points, null), 33L
        )

        assertEquals(StudioMeshWarpKeyframePlanner.MAX_KEYFRAMES, result.size)
        assertEquals(0L, result.first().timeMs)
        assertEquals(299L * 33L, result.last().timeMs)
        assertEquals(0f, result.first().pins.single().centerX, 0.0001f)
        assertEquals(1f, result.last().pins.single().centerX, 0.0001f)
        assertTrue(result.zipWithNext().all { (a, b) -> a.timeMs < b.timeMs })
    }

    @Test fun rejectsTracksOutsideTheSupportedAnimationDuration() {
        val pin = StudioMeshWarpPin("subject", 0.5f, 0.5f, 0f, 0f, 0.2f)
        val points = listOf(point(0, 0.5f, 0.5f), point(1, 0.6f, 0.5f))
        val tooLongInterval = StudioMotionTrack(points, null)

        assertTrue(runCatching {
            StudioMotionTrackKeyframeBridge.createKeyframes(
                listOf(pin), "subject", tooLongInterval, frameIntervalMs = 1_000L
            )
        }.isSuccess)
        val overLimit = StudioMotionTrack((0..86_400).map { point(it, 0.5f, 0.5f) }, null)
        assertTrue(runCatching {
            StudioMotionTrackKeyframeBridge.createKeyframes(
                listOf(pin), "subject", overLimit, frameIntervalMs = 1_000L
            )
        }.exceptionOrNull()?.message?.contains("longer than the supported") == true)
    }
}
