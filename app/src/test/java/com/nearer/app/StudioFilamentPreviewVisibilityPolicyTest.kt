package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFilamentPreviewVisibilityPolicyTest {
    private fun actor(start: Float, end: Float) = StudioFilamentStoredActor(
        index = 0,
        uri = "content://character",
        visibilityStartFraction = start,
        visibilityEndFraction = end
    )

    @Test fun visibilityUsesInclusiveStartAndExclusiveEnd() {
        val value = actor(0.25f, 0.75f)
        assertFalse(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(value, 449_999L))
        assertTrue(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(value, 450_000L))
        assertTrue(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(value, 1_349_999L))
        assertFalse(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(value, 1_350_000L))
    }

    @Test fun fullMovieActorIsVisibleAcrossTheGuideTimeline() {
        val value = actor(0f, 1f)
        assertTrue(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(value, 0L))
        assertTrue(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(value, 1_799_999L))
        assertFalse(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(value, 1_800_000L))
    }

    @Test fun invalidAndEmptyWindowsFailClosed() {
        assertFalse(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor(0.8f, 0.2f), 900_000L))
        assertFalse(StudioFilamentPreviewVisibilityPolicy.isVisibleAt(actor(Float.NaN, 1f), 900_000L))
    }
}
