package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFilamentSharedSceneFramePlannerTest {
    private fun actor(id: String, z: Int, start: Long = 0L, end: Long = 10_000L) =
        StudioFilamentMovieActor(id, byteArrayOf(1), z, timelineStartMs = start, timelineEndMs = end)

    private fun sample(id: String, name: String = "Walk", timeUs: Long = 0L) =
        Studio3DAnimationExportSample(id, name, timeUs)

    @Test
    fun ordersVisibleActorsBackToFrontWithStableActorIdTieBreak() {
        val result = StudioFilamentSharedSceneFramePlanner.compile(
            listOf(actor("zeta", 2), actor("beta", 1), actor("alpha", 1)),
            500_000L,
            emptyList()
        )
        assertTrue(result.errors.toString(), result.isValid)
        assertEquals(listOf("alpha", "beta", "zeta"), result.frame!!.actorsBackToFront.map { it.actorId })
    }

    @Test
    fun appliesInclusiveStartAndExclusiveEndAtMicrosecondPrecision() {
        val result = StudioFilamentSharedSceneFramePlanner.compile(
            listOf(actor("hero", 1, 1_000L, 2_000L)),
            1_000_000L,
            emptyList()
        )
        assertTrue(result.isValid)
        assertEquals(listOf("hero"), result.frame!!.actorsBackToFront.map { it.actorId })

        val end = StudioFilamentSharedSceneFramePlanner.compile(
            listOf(actor("hero", 1, 1_000L, 2_000L)),
            2_000_000L,
            emptyList()
        )
        assertTrue(end.isValid)
        assertTrue(end.frame!!.actorsBackToFront.isEmpty())
    }

    @Test
    fun retainsOnlyVisibleActorsAnimationSamplesAndLeavesOthersInRestPose() {
        val result = StudioFilamentSharedSceneFramePlanner.compile(
            listOf(actor("hero", 1), actor("dragon", 2, 2_000L, 3_000L)),
            1_000_000L,
            listOf(sample("hero", timeUs = 125_000L))
        )
        assertTrue(result.isValid)
        assertEquals(setOf("hero"), result.frame!!.animationByActorId.keys)
        assertEquals(125_000L, result.frame!!.animationByActorId.getValue("hero").animationTimeUs)
    }

    @Test
    fun rejectsUnknownAndDuplicateAnimationSamples() {
        val unknown = StudioFilamentSharedSceneFramePlanner.compile(
            listOf(actor("hero", 1)), 0L, listOf(sample("ghost"))
        )
        assertFalse(unknown.isValid)
        assertNull(unknown.frame)
        assertTrue(unknown.errors.any { it.contains("unloaded actors") })

        val duplicate = StudioFilamentSharedSceneFramePlanner.compile(
            listOf(actor("hero", 1)), 0L, listOf(sample("hero"), sample("hero", "Run"))
        )
        assertFalse(duplicate.isValid)
        assertTrue(duplicate.errors.any { it.contains("only one animation sample") })
    }

    @Test
    fun rejectsMalformedSceneIdentityAndTime() {
        val result = StudioFilamentSharedSceneFramePlanner.compile(
            listOf(actor("hero", 1), actor("hero", 2)),
            -1L,
            emptyList()
        )
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("negative") })
        assertTrue(result.errors.any { it.contains("unique") })
    }
}
