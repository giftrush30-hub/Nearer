package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMedia3TransformCompilerTest {
    private fun transform(
        x: Float = 0f,
        y: Float = 0f,
        scaleX: Float = 1f,
        scaleY: Float = 1f,
        rotation: Float = 0f,
        opacity: Float = 1f,
        left: Float = 0f,
        top: Float = 0f,
        right: Float = 1f,
        bottom: Float = 1f,
        blur: Float = 0f,
        feather: Float = 0f
    ) = StudioVisualTransform(
        x, y, scaleX, scaleY, rotation, opacity,
        left, top, right, bottom, blur, feather
    )

    @Test fun plansCropScaleRotationBlurAndOpacityWithoutAndroidGraphicsRuntime() {
        val result = StudioTransformEffectPlanner.plan(
            transform(scaleX = 1.5f, scaleY = 0.75f, rotation = -90f, opacity = 0.6f,
                left = 0.1f, top = 0.2f, right = 0.9f, bottom = 0.8f, blur = 4f)
        )
        assertTrue(result.isValid)
        val plan = result.plan!!
        assertNotNull(plan.crop)
        assertEquals(-0.8f, plan.crop!!.left, 0.0001f)
        assertEquals(0.8f, plan.crop!!.right, 0.0001f)
        assertEquals(-0.6f, plan.crop!!.bottom, 0.0001f)
        assertEquals(0.6f, plan.crop!!.top, 0.0001f)
        assertEquals(1.5f, plan.scaleX, 0f)
        assertEquals(0.75f, plan.scaleY, 0f)
        assertEquals(270f, plan.rotationDegrees, 0.0001f)
        assertEquals(4f, plan.blurRadius, 0f)
        assertEquals(0.6f, plan.opacity, 0f)
        assertFalse(plan.needsTranslation)
        assertTrue(plan.needsScaleOrRotation)
        assertTrue(plan.needsBlur)
        assertTrue(plan.needsOpacity)
    }

    @Test fun identityTransformProducesAnEmptyPurePlan() {
        val result = StudioTransformEffectPlanner.plan(transform())
        assertTrue(result.isValid)
        val plan = result.plan!!
        assertNull(plan.crop)
        assertFalse(plan.needsTranslation)
        assertFalse(plan.needsScaleOrRotation)
        assertFalse(plan.needsBlur)
        assertFalse(plan.needsOpacity)
    }

    @Test fun plansTranslationInNormalizedFrameCoordinates() {
        val translated = StudioTransformEffectPlanner.plan(transform(x = 0.2f, y = -0.35f, feather = 0.02f))
        assertTrue(translated.isValid)
        val plan = translated.plan!!
        assertEquals(0.2f, plan.translationX, 0f)
        assertEquals(-0.35f, plan.translationY, 0f)
        assertTrue(plan.needsTranslation)
        assertFalse(translated.errors.any { it.contains("translation") })
    }

    @Test fun rejectsNonFiniteAndOutOfRangeValues() {
        val result = StudioTransformEffectPlanner.plan(transform(scaleX = Float.NaN))
        assertFalse(result.isValid)
        assertTrue(result.errors.single().contains("non-finite"))
        val invalidOpacity = StudioTransformEffectPlanner.plan(transform(opacity = 1.2f))
        assertFalse(invalidOpacity.isValid)
        val invalidTranslation = StudioTransformEffectPlanner.plan(transform(x = 2.1f))
        assertFalse(invalidTranslation.isValid)
    }

    @Test fun normalizesNegativeRotationIntoMedia3Range() {
        val result = StudioTransformEffectPlanner.plan(transform(rotation = -90f))
        assertTrue(result.isValid)
        assertNotNull(result.plan)
        assertEquals(270f, result.plan!!.rotationDegrees, 0.0001f)
    }
}
