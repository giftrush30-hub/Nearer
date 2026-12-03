package com.nearer.app

import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFilamentSharedScenePolicyTest {
    private fun actors(count: Int = 1) = (0 until count).map { index ->
        StudioFilamentMovieActor(
            actorId = "actor-$index",
            glbBytes = byteArrayOf(1, 2, 3),
            zIndex = index
        )
    }

    @Test
    fun sharedTargetIsCountedOnceForAllActors() {
        val roster = actors(StudioFilamentMultiActorFramePolicy.MAX_ACTORS)
        assertTrue(
            StudioFilamentMultiActorFramePolicy.validate(3840, 2160, roster)
                .any { it.contains("GPU target budget") }
        )
        assertTrue(
            StudioFilamentSharedScenePolicy.validate(3840, 2160, roster).isEmpty()
        )
    }

    @Test
    fun rejectsDuplicateActorIdsAndInvalidVisibility() {
        val duplicate = listOf(
            StudioFilamentMovieActor("same", byteArrayOf(1), 0),
            StudioFilamentMovieActor("same", byteArrayOf(2), 1)
        )
        assertTrue(StudioFilamentSharedScenePolicy.validate(640, 480, duplicate)
            .any { it.contains("unique ID") })

        val invalidWindow = listOf(
            StudioFilamentMovieActor("actor", byteArrayOf(1), 0, timelineStartMs = 5, timelineEndMs = 5)
        )
        assertTrue(StudioFilamentSharedScenePolicy.validate(640, 480, invalidWindow)
            .any { it.contains("visibility window") })
    }

    @Test
    fun preservesAggregateSourceAndActorLimits() {
        val tooMany = actors(StudioFilamentMultiActorFramePolicy.MAX_ACTORS + 1)
        assertTrue(StudioFilamentSharedScenePolicy.validate(640, 480, tooMany)
            .any { it.contains("at most") })

        val tooLarge = listOf(
            StudioFilamentMovieActor(
                actorId = "large",
                glbBytes = ByteArray((StudioFilamentMultiActorFramePolicy.MAX_TOTAL_GLB_BYTES + 1L).toInt()),
                zIndex = 0
            )
        )
        assertTrue(StudioFilamentSharedScenePolicy.validate(640, 480, tooLarge)
            .any { it.contains("96 MiB") })
    }
}
