package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFilamentMultiActorFramePolicyTest {
    private fun actor(id: String, bytes: ByteArray = byteArrayOf(1)) =
        StudioFilamentMovieActor(actorId = id, glbBytes = bytes, zIndex = 0)

    @Test
    fun actorIsVisibleOnlyInsideItsInclusiveStartExclusiveEndWindow() {
        val timedActor = actor("hero").copy(timelineStartMs = 1_000L, timelineEndMs = 2_500L)
        assertFalse(StudioFilamentMultiActorFramePolicy.isActorVisibleAt(timedActor, 999_999L))
        assertTrue(StudioFilamentMultiActorFramePolicy.isActorVisibleAt(timedActor, 1_000_000L))
        assertTrue(StudioFilamentMultiActorFramePolicy.isActorVisibleAt(timedActor, 2_499_999L))
        assertFalse(StudioFilamentMultiActorFramePolicy.isActorVisibleAt(timedActor, 2_500_000L))
    }

    @Test
    fun rejectsInvalidActorTimelineWindows() {
        val errors = StudioFilamentMultiActorFramePolicy.validate(
            1280, 720, listOf(actor("hero").copy(timelineStartMs = 2_000L, timelineEndMs = 1_000L))
        )
        assertTrue(errors.any { it.contains("valid, positive movie timeline range") })
    }

    @Test
    fun fullMovieSentinelRemainsVisibleWithoutTimestampOverflow() {
        val legacyActor = actor("legacy")
        assertTrue(StudioFilamentMultiActorFramePolicy.isActorVisibleAt(legacyActor, 0L))
        assertTrue(StudioFilamentMultiActorFramePolicy.isActorVisibleAt(legacyActor, 1_800_000_000L))
    }

    @Test
    fun rejectsInvalidActorOpacityAndMaskGeometry() {
        val invalidOpacity = StudioFilamentMultiActorFramePolicy.validate(
            1280, 720, listOf(actor("hero").copy(opacity = 1.5f))
        )
        assertTrue(invalidOpacity.any { it.contains("opacity") })
        val invalidMask = StudioFilamentMultiActorFramePolicy.validate(
            1280, 720, listOf(actor("hero").copy(mask = StudioFilamentActorMask(enabled = true, radiusX = 0f)))
        )
        assertTrue(invalidMask.any { it.contains("mask") })
    }

    @Test
    fun acceptsSevenActorsWithinTheBoundedHdTargetBudget() {
        val actors = (1..7).map { actor("actor-$it") }
        assertTrue(
            StudioFilamentMultiActorFramePolicy.validate(1920, 1080, actors).toString(),
            StudioFilamentMultiActorFramePolicy.validate(1920, 1080, actors).isEmpty()
        )
    }

    @Test
    fun rejectsMoreThanSevenSimultaneouslyLoadedActors() {
        val errors = StudioFilamentMultiActorFramePolicy.validate(
            1280, 720, (1..8).map { actor("actor-$it") }
        )
        assertTrue(errors.any { it.contains("at most 7") })
    }

    @Test
    fun rejectsDuplicateOrMalformedActorIds() {
        val errors = StudioFilamentMultiActorFramePolicy.validate(
            1280, 720, listOf(actor("hero"), actor("hero"), actor(" "))
        )
        assertTrue(errors.any { it.contains("unique ID") })
        assertTrue(errors.any { it.contains("1–128 characters") })
    }

    @Test
    fun rejectsMissingLocalGlbBytesAndEmptyScenes() {
        val missingModel = StudioFilamentMultiActorFramePolicy.validate(
            1280, 720, listOf(actor("hero", byteArrayOf()))
        )
        assertTrue(missingModel.any { it.contains("locally available GLB") })
        assertTrue(
            StudioFilamentMultiActorFramePolicy.validate(1280, 720, emptyList())
                .any { it.contains("at least one") }
        )
    }

    @Test
    fun rejectsOversizedGpuTargetsWithoutSilentlyReducingResolution() {
        val errors = StudioFilamentMultiActorFramePolicy.validate(
            3840, 2160, listOf(actor("hero"), actor("dragon"), actor("third"))
        )
        assertFalse(errors.isEmpty())
        assertTrue(errors.any { it.contains("GPU target budget") })
    }

    @Test
    fun rejectsInvalidDimensionsAndPixelCounts() {
        assertTrue(
            StudioFilamentMultiActorFramePolicy.validate(0, 720, listOf(actor("hero")))
                .any { it.contains("dimensions") }
        )
        assertTrue(
            StudioFilamentMultiActorFramePolicy.validate(3840, 2160, listOf(actor("hero")))
                .isEmpty()
        )
    }
    @Test
    fun enforcesAggregateGlbSourceDataBudgetWithoutLargeTestAllocations() {
        assertTrue(
            StudioFilamentMultiActorFramePolicy.validateTotalGlbBytes(
                StudioFilamentMultiActorFramePolicy.MAX_TOTAL_GLB_BYTES
            ) == null
        )
        val error = StudioFilamentMultiActorFramePolicy.validateTotalGlbBytes(
            StudioFilamentMultiActorFramePolicy.MAX_TOTAL_GLB_BYTES + 1L
        )
        assertTrue(error.orEmpty().contains("96 MiB"))
        assertTrue(StudioFilamentMultiActorFramePolicy.validateTotalGlbBytes(-1L) != null)
    }
}
