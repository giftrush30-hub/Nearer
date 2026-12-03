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
    fun estimatesBase64PngAndRecognizesJpegWebpAndKtx2Dimensions() {
        val png = pngHeader(8, 4)
        val dataUri = "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(png)
        val dataUriGlb = glb(
            """{"asset":{"version":"2.0"},"images":[{"uri":"$dataUri"}]}"""
        )
        val dataUriEstimate = StudioGlbTextureMemoryEstimator.estimate(dataUriGlb)
        assertTrue(dataUriEstimate.errors.toString(), dataUriEstimate.isValid)
        assertEquals(8L * 4L * 4L + (8L * 4L * 4L + 2L) / 3L, dataUriEstimate.decodedBytes)

        val jpeg = byteArrayOf(
            0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0xc0.toByte(),
            0x00, 0x11, 0x08, 0x00, 0x02, 0x00, 0x03,
            0x01, 0x01, 0x11, 0x00, 0x02, 0x11, 0x01, 0x03, 0x11, 0x01
        )
        val jpegJson = """{"asset":{"version":"2.0"},"buffers":[{"byteLength":${jpeg.size}}],"bufferViews":[{"buffer":0,"byteLength":${jpeg.size}}],"images":[{"bufferView":0,"mimeType":"image/jpeg"}]}"""
        val jpegEstimate = StudioGlbTextureMemoryEstimator.estimate(glb(jpegJson, jpeg))
        assertTrue(jpegEstimate.errors.toString(), jpegEstimate.isValid)
        assertEquals(3L * 2L * 4L + (3L * 2L * 4L + 2L) / 3L, jpegEstimate.decodedBytes)

        val webp = ByteArray(30).also {
            "RIFF".toByteArray(Charsets.US_ASCII).copyInto(it, 0)
            "WEBP".toByteArray(Charsets.US_ASCII).copyInto(it, 8)
            "VP8X".toByteArray(Charsets.US_ASCII).copyInto(it, 12)
            it[24] = 7
            it[27] = 3
        }
        val webpJson = """{"asset":{"version":"2.0"},"buffers":[{"byteLength":${webp.size}}],"bufferViews":[{"buffer":0,"byteLength":${webp.size}}],"images":[{"bufferView":0,"mimeType":"image/webp"}]}"""
        val webpEstimate = StudioGlbTextureMemoryEstimator.estimate(glb(webpJson, webp))
        assertTrue(webpEstimate.errors.toString(), webpEstimate.isValid)
        assertEquals(8L * 4L * 4L + (8L * 4L * 4L + 2L) / 3L, webpEstimate.decodedBytes)

        val lossyWebp = ByteArray(30).also {
            "RIFF".toByteArray(Charsets.US_ASCII).copyInto(it, 0)
            "WEBP".toByteArray(Charsets.US_ASCII).copyInto(it, 8)
            "VP8 ".toByteArray(Charsets.US_ASCII).copyInto(it, 12)
            it[23] = 0x9d.toByte()
            it[24] = 0x01
            it[25] = 0x2a
            it[26] = 10
            it[28] = 5
        }
        val lossyWebpJson = """{"asset":{"version":"2.0"},"buffers":[{"byteLength":${lossyWebp.size}}],"bufferViews":[{"buffer":0,"byteLength":${lossyWebp.size}}],"images":[{"bufferView":0,"mimeType":"image/webp"}]}"""
        val lossyWebpEstimate = StudioGlbTextureMemoryEstimator.estimate(glb(lossyWebpJson, lossyWebp))
        assertTrue(lossyWebpEstimate.errors.toString(), lossyWebpEstimate.isValid)
        assertEquals(10L * 5L * 4L + (10L * 5L * 4L + 2L) / 3L, lossyWebpEstimate.decodedBytes)

        val ktx2 = ByteArray(28).also {
            byteArrayOf(0xab.toByte(), 0x4b, 0x54, 0x58, 0x20, 0x32, 0x30, 0xbb.toByte())
                .copyInto(it)
            ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putInt(20, 16).putInt(24, 8)
        }
        val ktxJson = """{"asset":{"version":"2.0"},"buffers":[{"byteLength":${ktx2.size}}],"bufferViews":[{"buffer":0,"byteLength":${ktx2.size}}],"images":[{"bufferView":0,"mimeType":"image/ktx2"}]}"""
        val ktxEstimate = StudioGlbTextureMemoryEstimator.estimate(glb(ktxJson, ktx2))
        assertTrue(ktxEstimate.errors.toString(), ktxEstimate.isValid)
        assertEquals(16L * 8L * 4L + (16L * 8L * 4L + 2L) / 3L, ktxEstimate.decodedBytes)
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
