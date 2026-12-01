package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMeshWarpKeyframePlannerTest {
    @Test fun interpolatesControlPointPositionOffsetAndRadius() {
        val start = StudioMeshWarpPin("waist", 0.4f, 0.5f, -0.1f, 0f, 0.15f)
        val end = StudioMeshWarpPin("waist", 0.6f, 0.7f, 0.1f, 0.2f, 0.25f)
        val frames = listOf(StudioMeshWarpKeyframe(0L, listOf(start)), StudioMeshWarpKeyframe(1_000L, listOf(end)))
        assertTrue(StudioMeshWarpKeyframePlanner.validate(listOf(start), frames).isEmpty())
        val middle = StudioMeshWarpKeyframePlanner.pinsAt(listOf(start), frames, 500_000L).single()
        assertEquals(0.5f, middle.centerX, 0.0001f)
        assertEquals(0.6f, middle.centerY, 0.0001f)
        assertEquals(0f, middle.offsetX, 0.0001f)
        assertEquals(0.1f, middle.offsetY, 0.0001f)
        assertEquals(0.2f, middle.radius, 0.0001f)
    }

    @Test fun clampsAnimationToFirstAndLastKeyframes() {
        val start = StudioMeshWarpPin("pin", 0.4f, 0.5f, 0f, 0f, 0.15f)
        val end = start.copy(centerX = 0.7f)
        val frames = listOf(StudioMeshWarpKeyframe(0L, listOf(start)), StudioMeshWarpKeyframe(1_000L, listOf(end)))
        assertEquals(start, StudioMeshWarpKeyframePlanner.pinsAt(listOf(start), frames, -1L).single())
        assertEquals(end, StudioMeshWarpKeyframePlanner.pinsAt(listOf(start), frames, 2_000_000L).single())
    }

    @Test fun rejectsUnsafeControlPointValuesInsideKeyframes() {
        val start = StudioMeshWarpPin("pin", 0.4f, 0.5f, 0f, 0f, 0.15f)
        val invalid = start.copy(offsetX = 0.8f)
        val frames = listOf(StudioMeshWarpKeyframe(0L, listOf(start)), StudioMeshWarpKeyframe(1_000L, listOf(invalid)))
        val errors = StudioMeshWarpPlanner.validate(StudioMeshWarpSettings(listOf(start), frames))
        assertTrue(errors.any { it.contains("movement must be within") })
    }

    @Test fun rejectsOutOfOrderFramesAndChangedControlPointIdentity() {
        val start = StudioMeshWarpPin("pin-a", 0.4f, 0.5f, 0f, 0f, 0.15f)
        val changed = StudioMeshWarpPin("pin-b", 0.6f, 0.5f, 0f, 0f, 0.15f)
        val frames = listOf(StudioMeshWarpKeyframe(1_000L, listOf(start)), StudioMeshWarpKeyframe(500L, listOf(changed)))
        val errors = StudioMeshWarpKeyframePlanner.validate(listOf(start), frames)
        assertTrue(errors.any { it.contains("strictly increasing") })
        assertTrue(errors.any { it.contains("ordered control-point IDs") })
    }
}
