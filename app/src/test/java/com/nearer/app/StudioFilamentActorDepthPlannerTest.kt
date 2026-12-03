package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFilamentActorDepthPlannerTest {
    @Test
    fun singleActorRemainsOnTheCameraCentrePlane() {
        assertEquals(0f, StudioFilamentActorDepthPlanner.offsetForRank(0, 1), 0f)
    }

    @Test
    fun actorPlanesAreStrictlyBackToFrontAndSymmetric() {
        val offsets = (0 until 7).map { StudioFilamentActorDepthPlanner.offsetForRank(it, 7) }
        assertTrue(offsets.zipWithNext().all { (back, front) -> front > back })
        assertEquals(-offsets.first(), offsets.last(), 0.0001f)
        assertEquals(0f, offsets[3], 0.0001f)
        assertTrue(offsets.last() - offsets.first() <= 0.36f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOutOfRangeActorRank() {
        StudioFilamentActorDepthPlanner.offsetForRank(2, 2)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMoreThanSevenDepthPlanes() {
        StudioFilamentActorDepthPlanner.offsetForRank(0, 8)
    }
}
