package com.nearer.app

import java.nio.ByteBuffer
import java.nio.ByteOrder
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

    private fun texturedGlb(width: Int, height: Int): ByteArray {
        val image = ByteArray(24).also {
            byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10).copyInto(it)
            ByteBuffer.wrap(it).order(ByteOrder.BIG_ENDIAN)
                .putInt(16, width)
                .putInt(20, height)
        }
        val json = """{"asset":{"version":"2.0"},"buffers":[{"byteLength":24}],"bufferViews":[{"buffer":0,"byteOffset":0,"byteLength":24}],"images":[{"bufferView":0,"mimeType":"image/png"}]}"""
        val jsonBytes = json.toByteArray(Charsets.UTF_8)
        val jsonLength = (jsonBytes.size + 3) / 4 * 4
        val binaryLength = (image.size + 3) / 4 * 4
        val total = 12 + 8 + jsonLength + 8 + binaryLength
        return ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x46546C67).putInt(2).putInt(total)
            putInt(jsonLength).putInt(0x4E4F534A).put(jsonBytes)
            repeat(jsonLength - jsonBytes.size) { put(0x20) }
            putInt(binaryLength).putInt(0x004E4942).put(image)
            repeat(binaryLength - image.size) { put(0) }
        }.array()
    }

    @Test
    fun sharedTargetIsCountedOnceForAllActors() {
        val roster = actors(StudioFilamentMultiActorFramePolicy.MAX_ACTORS)
        assertTrue(
            StudioFilamentMultiActorFramePolicy.validate(3840, 2160, roster)
                .any { it.contains("GPU target budget") }
        )
        val sharedSceneErrors = StudioFilamentSharedScenePolicy.validate(3840, 2160, roster)
        assertTrue(sharedSceneErrors.any { it.contains("120 MiB GPU target budget") })
    }

    @Test
    fun rejectsDuplicateActorIdsAndInvalidVisibility() {
        val duplicate = listOf(
            StudioFilamentMovieActor("same", byteArrayOf(1, 2, 3), 0),
            StudioFilamentMovieActor("same", byteArrayOf(1, 2, 3), 1)
        )
        assertTrue(StudioFilamentSharedScenePolicy.validate(640, 480, duplicate)
            .any { it.contains("unique ID") })

        val invalidWindow = listOf(
            StudioFilamentMovieActor("actor", byteArrayOf(1, 2, 3), 0, timelineStartMs = 5, timelineEndMs = 5)
        )
        assertTrue(StudioFilamentSharedScenePolicy.validate(640, 480, invalidWindow)
            .any { it.contains("visibility window") })
    }

    @Test
    fun preservesAggregateSourceAndActorLimits() {
        val tooMany = actors(StudioFilamentMultiActorFramePolicy.MAX_ACTORS + 1)
        assertTrue(StudioFilamentSharedScenePolicy.validate(640, 480, tooMany)
            .any { it.contains("at most") })

        assertTrue(
            StudioFilamentSharedScenePolicy.validateAggregateSourceBytes(
                StudioFilamentMultiActorFramePolicy.MAX_TOTAL_GLB_BYTES + 1L
            )?.contains("96 MiB") == true
        )
    }

    @Test
    fun rejectsAggregateDecodedTextureMemoryBeforeNativeSceneAllocation() {
        val roster = (0 until 3).map { index ->
            StudioFilamentMovieActor("large-texture-$index", texturedGlb(4096, 4096), index)
        }
        val errors = StudioFilamentSharedScenePolicy.validate(640, 480, roster)
        assertTrue(errors.joinToString(), errors.any { it.contains("192 MiB decoded-texture budget") })
    }

    @Test
    fun rejectsUninspectableGlbTextureMetadataBeforeNativeSceneAllocation() {
        val errors = StudioFilamentSharedScenePolicy.validate(640, 480, actors())
        assertTrue(errors.joinToString(), errors.any { it.contains("texture metadata could not be read") })
    }
}
