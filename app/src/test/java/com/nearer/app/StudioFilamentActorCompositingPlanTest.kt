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

    @Test fun carriesSavedAppearanceIntoDeterministicActorPasses() {
        val plan = StudioFilamentActorCompositingPlanner.plan(640, 480, listOf(
            StudioFilamentActorAppearance("top", 5, opacity = 0.35f, blendMode = StudioVisualBlendMode.MULTIPLY, maskCount = 1),
            StudioFilamentActorAppearance("bottom", 1, opacity = 1f, blendMode = StudioVisualBlendMode.NORMAL)
        ))
        assertTrue(plan.isValid)
        assertEquals("bottom", plan.passes[0].actorId)
        assertEquals(1f, plan.passes[0].opacity, 0.0001f)
        assertEquals(StudioVisualBlendMode.NORMAL, plan.passes[0].blendMode)
        assertEquals("top", plan.passes[1].actorId)
        assertEquals(0.35f, plan.passes[1].opacity, 0.0001f)
        assertEquals(StudioVisualBlendMode.MULTIPLY, plan.passes[1].blendMode)
        assertEquals(1, plan.passes[1].maskCount)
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
