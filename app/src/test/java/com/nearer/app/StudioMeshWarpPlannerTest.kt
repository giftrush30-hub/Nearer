package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMeshWarpPlannerTest {
    @Test fun acceptsSeveralManualLocalWarpPins() {
        val settings = StudioMeshWarpSettings(listOf(
            StudioMeshWarpPin("waist", 0.5f, 0.55f, 0.04f, 0f, 0.18f),
            StudioMeshWarpPin("shoulder", 0.5f, 0.28f, -0.02f, 0.01f, 0.12f)
        ))
        assertTrue(StudioMeshWarpPlanner.validate(settings).isEmpty())
    }

    @Test fun rejectsOutOfFramePositionsExcessiveMovementAndInvalidRadius() {
        val errors = StudioMeshWarpPlanner.validate(StudioMeshWarpSettings(listOf(
            StudioMeshWarpPin("bad", 1.2f, 0.5f, 0.4f, 0f, 0.8f)
        )))
        assertEquals(3, errors.size)
    }

    @Test fun rejectsDuplicateIdsNonFiniteValuesAndTooManyPins() {
        val duplicate = StudioMeshWarpPin("same", 0.5f, 0.5f, 0f, 0f, 0.1f)
        val errors = StudioMeshWarpPlanner.validate(StudioMeshWarpSettings(
            listOf(duplicate, duplicate, StudioMeshWarpPin("nan", Float.NaN, 0.5f, 0f, 0f, 0.1f)) +
                (0 until 6).map { StudioMeshWarpPin("pin-$it", 0.5f, 0.5f, 0f, 0f, 0.1f) }
        ))
        assertTrue(errors.any { it.contains("at most") })
        assertTrue(errors.any { it.contains("unique") })
        assertTrue(errors.any { it.contains("finite") })
    }
    @Test fun computesPixelAspectScaleForLandscapePortraitAndSquareFrames() {
        assertEquals(16f / 9f, StudioMeshWarpPlanner.pixelAspectScale(1920, 1080), 0.0001f)
        assertEquals(9f / 16f, StudioMeshWarpPlanner.pixelAspectScale(1080, 1920), 0.0001f)
        assertEquals(1f, StudioMeshWarpPlanner.pixelAspectScale(720, 720), 0.0001f)
    }

    @Test fun rejectsInvalidFrameDimensionsForWarpAspectScale() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            StudioMeshWarpPlanner.pixelAspectScale(0, 1080)
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            StudioMeshWarpPlanner.pixelAspectScale(1920, -1)
        }
    }

}
