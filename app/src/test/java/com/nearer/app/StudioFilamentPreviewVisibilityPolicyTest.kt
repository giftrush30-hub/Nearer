package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFilamentPreviewVisibilityPolicyTest {
    private fun actor(start: Float, end: Float) = StudioFilamentStoredActor(
        index = 0,
        uri = "content://local/character.glb",
        visibilityStartFraction = start,
        visibilityEndFraction = end
    )

    @Test
    fun visibilityUsesInclusiveStartAndExclusiveEndLikeExport() {
        val actor = actor(0.25f, 0.75f)
        val (start, end) = StudioFilamentPreviewVisibilityPolicy.windowFor(actor)

        assertEquals(450_000L, start)
        assertEquals(1_350_000L, end)
        assertFalse(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor, start - 1L))
        assertTrue(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor, start))
        assertTrue(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor, end - 1L))
        assertFalse(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor, end))
    }

    @Test
    fun visibilityMapsTheSameFractionsToTheActualMovieDuration() {
        val actor = actor(0.25f, 0.75f)
        val actualMovieDurationMs = 120_000L
        val (start, end) = StudioFilamentPreviewVisibilityPolicy.windowFor(actor, actualMovieDurationMs)

        assertEquals(30_000L, start)
        assertEquals(90_000L, end)
        assertFalse(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor, 29_999L, actualMovieDurationMs))
        assertTrue(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor, 30_000L, actualMovieDurationMs))
        assertTrue(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor, 89_999L, actualMovieDurationMs))
        assertFalse(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor, 90_000L, actualMovieDurationMs))
    }

    @Test
    fun fullMovieLegacyActorRemainsVisibleAcrossTimeline() {
        val actor = actor(0f, 1f)
        assertTrue(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor, 0L))
        assertTrue(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor, 900_000L))
        assertTrue(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor, 1_799_999L))
        assertFalse(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor, 1_800_000L))
    }

    @Test
    fun invalidFractionsAreSafelyBounded() {
        val actor = actor(Float.NaN, Float.POSITIVE_INFINITY)
        assertEquals(0L to 1_800_000L, StudioFilamentPreviewVisibilityPolicy.windowFor(actor))
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroDurationIsRejected() {
        StudioFilamentPreviewVisibilityPolicy.windowFor(actor(0f, 1f), 0L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun durationBeyondExportLimitIsRejected() {
        StudioFilamentPreviewVisibilityPolicy.windowFor(
            actor(0f, 1f),
            Studio3DAnimationExportPlan.MAX_DURATION_MS + 1L
        )
    }
}
