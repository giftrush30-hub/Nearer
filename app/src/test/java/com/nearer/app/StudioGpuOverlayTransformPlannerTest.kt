package com.nearer.app

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StudioGpuOverlayTransformPlannerTest {
    @Test fun defaultTransformProducesIdentityMatrix() {
        val plan = StudioGpuOverlayTransformPlanner.plan(1920, 1080, 1920, 1080, StudioGpuOverlayTransform())
        assertTrue(plan.errors.joinToString(), plan.isValid)
        val expected = floatArrayOf(
            1f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f,
            0f, 0f, 1f, 0f,
            0f, 0f, 0f, 1f
        )
        expected.indices.forEach { assertEquals("matrix[$it]", expected[it], plan.matrix!![it], 0.0001f) }
    }

    @Test fun accountsForOverlayAndBackgroundAnchors() {
        val plan = StudioGpuOverlayTransformPlanner.plan(
            1280, 720, 1920, 1080,
            StudioGpuOverlayTransform(backgroundAnchorX = 0.5f, backgroundAnchorY = -0.25f)
        )
        assertTrue(plan.errors.joinToString(), plan.isValid)
        assertEquals(0.5f, plan.matrix!![12], 0.0001f)
        assertEquals(-0.25f, plan.matrix[13], 0.0001f)
    }

    @Test fun appliesScaleAndRotation() {
        val identity = StudioGpuOverlayTransformPlanner.plan(
            1920, 1080, 1920, 1080, StudioGpuOverlayTransform()
        ).matrix!!
        val transformed = StudioGpuOverlayTransformPlanner.plan(
            1920, 1080, 1920, 1080,
            StudioGpuOverlayTransform(scaleX = 0.5f, scaleY = 0.75f, rotationDegrees = 90f)
        )
        assertTrue(transformed.errors.joinToString(), transformed.isValid)
        assertNotEquals(identity.toList(), transformed.matrix!!.toList())
        assertTrue(transformed.matrix.all { it.isFinite() })
    }

    @Test fun supportsNegativeScaleForHorizontalOrVerticalMirroring() {
        val plan = StudioGpuOverlayTransformPlanner.plan(
            1920, 1080, 1920, 1080,
            StudioGpuOverlayTransform(scaleX = -1f, scaleY = 1f)
        )
        assertTrue(plan.errors.joinToString(), plan.isValid)
    }

    @Test fun rejectsInvalidDimensionsAnchorsScaleAndRotation() {
        assertFalse(StudioGpuOverlayTransformPlanner.plan(0, 1, 1, 1, StudioGpuOverlayTransform()).isValid)
        assertFalse(
            StudioGpuOverlayTransformPlanner.plan(
                1, 1, 1, 1, StudioGpuOverlayTransform(backgroundAnchorX = 1.1f)
            ).isValid
        )
        assertFalse(
            StudioGpuOverlayTransformPlanner.plan(
                1, 1, 1, 1, StudioGpuOverlayTransform(scaleX = 0f)
            ).isValid
        )
        assertFalse(
            StudioGpuOverlayTransformPlanner.plan(
                1, 1, 1, 1, StudioGpuOverlayTransform(rotationDegrees = Float.NaN)
            ).isValid
        )
        assertFalse(
            StudioGpuOverlayTransformPlanner.plan(
                1, 1, 1, 1, StudioGpuOverlayTransform(scaleX = Float.MIN_VALUE)
            ).isValid
        )
    }
}
