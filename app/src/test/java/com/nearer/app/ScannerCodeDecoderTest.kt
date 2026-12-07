package com.nearer.app

import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.nio.ByteBuffer

class ScannerCodeDecoderTest {
    @Test fun readsQrCodeWithoutNetworkOrAi() {
        val message = "https://nearer.example/hello"
        val matrix = QRCodeWriter().encode(message, BarcodeFormat.QR_CODE, 180, 180)
        val pixels = ByteArray(matrix.width * matrix.height) { index ->
            val x = index % matrix.width
            val y = index / matrix.width
            if (matrix.get(x, y)) 0.toByte() else 255.toByte()
        }

        val result = ScannerCodeDecoder.decodeLuminance(pixels, matrix.width, matrix.height)

        assertNotNull(result)
        assertEquals(message, result?.text)
        assertEquals("QR_CODE", result?.format)
    }

    @Test fun readsCode128BarcodeWithoutNetworkOrAi() {
        val message = "NEARER-2026-001"
        val matrix = MultiFormatWriter().encode(message, BarcodeFormat.CODE_128, 360, 120)
        val result = ScannerCodeDecoder.decodeLuminance(matrix.toLuminanceBytes(), matrix.width, matrix.height)

        assertNotNull(result)
        assertEquals(message, result?.text)
        assertEquals("CODE_128", result?.format)
    }

    @Test fun returnsNoResultForAnEmptyFrame() {
        assertNull(ScannerCodeDecoder.decodeLuminance(ByteArray(64 * 64) { 255.toByte() }, 64, 64))
    }

    @Test fun rejectsInvalidFrameDimensions() {
        assertNull(ScannerCodeDecoder.decodeLuminance(byteArrayOf(0, 1, 2), 8, 8))
    }

    @Test fun copiesStridedCameraLuminanceWithoutAllocatingTheFullFrame() {
        val buffer = ByteBuffer.wrap(byteArrayOf(
            99, 99,
            10, 11, 12, 13, 90, 90,
            20, 21, 22, 23, 90, 90,
            30, 31, 32, 33, 90, 90
        )).apply { position(2) }
        val sampled = ScannerCodeDecoder.copySampledLuminance(
            buffer = buffer,
            width = 4,
            height = 3,
            rowStride = 6,
            pixelStride = 1,
            maxEdge = 2
        )
        assertNotNull(sampled)
        assertEquals(listOf(10, 12, 30, 32), sampled?.map { it.toInt() })
    }

    @Test fun usesPowerOfTwoSamplingAndKeepsOddFrameEdgesInsideLimit() {
        assertEquals(1, ScannerCodeDecoder.sampleSizeFor(1280, 720))
        assertEquals(2, ScannerCodeDecoder.sampleSizeFor(2560, 1440))
        assertEquals(4, ScannerCodeDecoder.sampleSizeFor(2561, 1440))
        assertEquals(1281, ((2561L + 1L) / 2L).toInt())
        assertEquals(641, ((2561L + 3L) / 4L).toInt())
    }

    @Test fun rejectsInvalidCameraPlaneDimensionsAndStrides() {
        assertNull(ScannerCodeDecoder.copySampledLuminance(ByteBuffer.allocate(4), 4, 4, 0, 1))
        assertNull(ScannerCodeDecoder.copySampledLuminance(ByteBuffer.allocate(4), -1, 4, 4, 1))
    }

    private fun BitMatrix.toLuminanceBytes(): ByteArray = ByteArray(width * height) { index ->
        val x = index % width
        val y = index / width
        if (get(x, y)) 0.toByte() else 255.toByte()
    }
}
