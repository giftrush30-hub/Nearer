package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFilamentActorCompositingPlanTest {
    @Test fun assignsDeterministicUniqueVisibilityBitsAndLightChannelsInBackToFrontOrder() {
        val plan = StudioFilamentActorCompositingPlanner.plan(1920, 1080, listOf(
            StudioFilamentActorAppearance("front", 2),
            StudioFilamentActorAppearance("back", 0),
            StudioFilamentActorAppearance("middle", 1)
        ))
        assertTrue(plan.isValid)
        assertEquals(listOf("back", "middle", "front"), plan.passes.map { it.actorId })
        assertEquals(listOf(2, 4, 8), plan.passes.map { it.visibilityBit })
        assertEquals(listOf(0, 1, 2), plan.passes.map { it.lightChannel })
    }

    @Test fun enforcesActorOpacityMaskAndMemoryBudgets() {
        assertFalse(StudioFilamentActorCompositingPlanner.plan(
            640, 480, listOf(StudioFilamentActorAppearance("bad", 0, opacity = 1.1f))
        ).isValid)
        assertFalse(StudioFilamentActorCompositingPlanner.plan(
            640, 480, listOf(StudioFilamentActorAppearance("bad", 0, maskCount = 9))
        ).isValid)
        assertFalse(StudioFilamentActorCompositingPlanner.plan(
            3840, 2160, listOf(StudioFilamentActorAppearance("actor", 0))
        ).isValid)
    }

    @Test fun actorPixelReferenceAppliesFeatherMaskAndOpacityBeforeBlend() {
        val result = StudioFilamentActorCompositeReference.composite(
            backdrop = StudioRgba(0f, 0f, 0f, 1f),
            actor = StudioRgba(1f, 0f, 0f, 1f),
            opacity = 0.5f,
            maskAlpha = 0.5f,
            blendMode = StudioVisualBlendMode.NORMAL
        )
        assertEquals(0.25f, result.red, 0.0001f)
        assertEquals(0f, result.green, 0.0001f)
        assertEquals(1f, result.alpha, 0.0001f)
    }
}
