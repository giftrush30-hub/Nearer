package com.nearer.app

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioGlbTextureMemoryEstimatorTest {
    private fun glb(json: String, binary: ByteArray? = null): ByteArray {
        val jsonBytes = json.toByteArray(Charsets.UTF_8)
        val jsonLength = (jsonBytes.size + 3) / 4 * 4
        val binLength = binary?.let { (it.size + 3) / 4 * 4 } ?: 0
        val total = 12 + 8 + jsonLength + if (binary != null) 8 + binLength else 0
        return ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x46546C67).putInt(2).putInt(total)
            putInt(jsonLength).putInt(0x4E4F534A).put(jsonBytes)
            repeat(jsonLength - jsonBytes.size) { put(0x20) }
            if (binary != null) {
                putInt(binLength).putInt(0x004E4942).put(binary)
                repeat(binLength - binary.size) { put(0) }
            }
        }.array()
    }

    private fun pngHeader(width: Int, height: Int): ByteArray =
        ByteArray(24).also {
            val signature = byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10)
            signature.copyInto(it)
            ByteBuffer.wrap(it).order(ByteOrder.BIG_ENDIAN).putInt(16, width).putInt(20, height)
        }

    private fun embeddedPng(width: Int, height: Int): ByteArray {
        val image = pngHeader(width, height)
        val json = """{"asset":{"version":"2.0"},"buffers":[{"byteLength":${image.size}}],"bufferViews":[{"buffer":0,"byteOffset":0,"byteLength":${image.size}}],"images":[{"bufferView":0,"mimeType":"image/png"}]}"""
        return glb(json, image)
    }

    @Test
    fun estimatesRgbaStorageAndFullMipAllowanceForEmbeddedPng() {
        val result = StudioGlbTextureMemoryEstimator.estimate(embeddedPng(1024, 512))
        assertTrue(result.errors.toString(), result.isValid)
        assertEquals(1, result.textureCount)
        val base = 1024L * 512L * 4L
        assertEquals(base + (base + 2L) / 3L, result.decodedBytes)
    }

    @Test
    fun acceptsModelsWithoutTexturesAtZeroTextureCost() {
        val result = StudioGlbTextureMemoryEstimator.estimate(
            glb("""{"asset":{"version":"2.0"}}""")
        )
        assertTrue(result.isValid)
        assertEquals(0, result.textureCount)
        assertEquals(0L, result.decodedBytes)
    }

    @Test
    fun rejectsImagesWithInvalidBufferViewAndUnknownEncoding() {
        val invalidView = glb(
            """{"asset":{"version":"2.0"},"images":[{"bufferView":3,"mimeType":"image/png"}]}"""
        )
        assertFalse(StudioGlbTextureMemoryEstimator.estimate(invalidView).isValid)

        val unknownImage = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        val unknownJson = """{"asset":{"version":"2.0"},"buffers":[{"byteLength":8}],"bufferViews":[{"buffer":0,"byteLength":8}],"images":[{"bufferView":0,"mimeType":"image/unknown"}]}"""
        val unknown = StudioGlbTextureMemoryEstimator.estimate(glb(unknownJson, unknownImage))
        assertFalse(unknown.isValid)
        assertTrue(unknown.errors.any { it.contains("unsupported") })
    }

    @Test
    fun rejectsZeroAndOversizedTextureDimensions() {
        assertFalse(StudioGlbTextureMemoryEstimator.estimate(embeddedPng(0, 100)).isValid)
        assertFalse(StudioGlbTextureMemoryEstimator.estimate(embeddedPng(16_385, 1)).isValid)
    }

    @Test
    fun enforcesAggregateDecodedTextureBudget() {
        assertEquals(null, StudioGlbTextureMemoryEstimator.validateAggregate(
            StudioGlbTextureMemoryEstimator.MAX_TOTAL_DECODED_BYTES
        ))
        assertTrue(
            StudioGlbTextureMemoryEstimator.validateAggregate(
                StudioGlbTextureMemoryEstimator.MAX_TOTAL_DECODED_BYTES + 1L
            ).orEmpty().contains("192 MiB")
        )
        assertTrue(StudioGlbTextureMemoryEstimator.validateAggregate(-1L) != null)
    }
}
