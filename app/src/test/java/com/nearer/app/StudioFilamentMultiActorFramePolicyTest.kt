package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFilamentMultiActorFramePolicyTest {
    private fun emptyGlb(): ByteArray {
        val json = """{"asset":{"version":"2.0"}}"""
        val jsonBytes = json.toByteArray(Charsets.UTF_8)
        val jsonLength = (jsonBytes.size + 3) / 4 * 4
        val total = 12 + 8 + jsonLength
        return java.nio.ByteBuffer.allocate(total).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x46546C67).putInt(2).putInt(total)
            putInt(jsonLength).putInt(0x4E4F534A).put(jsonBytes)
            repeat(jsonLength - jsonBytes.size) { put(0x20) }
        }.array()
    }

    private fun actor(id: String, bytes: ByteArray = emptyGlb()) =
        StudioFilamentMovieActor(actorId = id, glbBytes = bytes, zIndex = 0)

    @Test
    fun actorIsVisibleAtInclusiveStartAndExclusiveEnd() {
        val actor = actor("hero").copy(timelineStartMs = 1_000L, timelineEndMs = 2_500L)
        assertFalse(StudioFilamentMultiActorFramePolicy.isActorVisibleAt(actor, 999_999L))
        assertTrue(StudioFilamentMultiActorFramePolicy.isActorVisibleAt(actor, 1_000_000L))
        assertTrue(StudioFilamentMultiActorFramePolicy.isActorVisibleAt(actor, 2_499_999L))
        assertFalse(StudioFilamentMultiActorFramePolicy.isActorVisibleAt(actor, 2_500_000L))
    }

    @Test
    fun rejectsInvalidVisibilityWindows() {
        val errors = StudioFilamentMultiActorFramePolicy.validate(
            1280, 720, listOf(actor("hero").copy(timelineStartMs = 2_000L, timelineEndMs = 1_000L))
        )
        assertTrue(errors.any { it.contains("visibility window") })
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
