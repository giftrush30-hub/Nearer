package com.nearer.app

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.nio.ByteBuffer

internal data class ScannerCodeResult(
    val text: String,
    val format: String
)

/**
 * Decodes QR codes and common barcodes directly from camera luminance pixels.
 * This uses ZXing's local algorithms only: no network and no AI model.
 */
internal object ScannerCodeDecoder {
    const val MAX_FRAME_EDGE = 1280

    private val hints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to BarcodeFormat.values().toList(),
        DecodeHintType.TRY_HARDER to true
    )

    /** Reads camera luminance with stride awareness and bounds memory to a small frame. */
    fun copySampledLuminance(
        buffer: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
        pixelStride: Int,
        maxEdge: Int = MAX_FRAME_EDGE
    ): ByteArray? {
        if (width <= 0 || height <= 0 || rowStride <= 0 || pixelStride <= 0 || maxEdge <= 0) return null
        val sample = sampleSizeFor(width, height, maxEdge)
        val outputWidth = ((width.toLong() + sample - 1L) / sample).toInt()
        val outputHeight = ((height.toLong() + sample - 1L) / sample).toInt()
        val outputSize = outputWidth.toLong() * outputHeight.toLong()
        if (outputSize <= 0L || outputSize > Int.MAX_VALUE) return null
        val output = ByteArray(outputSize.toInt())
        val start = buffer.position().toLong()
        val limit = buffer.limit().toLong()
        for (outY in 0 until outputHeight) {
            val sourceY = outY.toLong() * sample
            val rowStart = start + sourceY * rowStride.toLong()
            for (outX in 0 until outputWidth) {
                val sourceX = outX.toLong() * sample
                val index = rowStart + sourceX * pixelStride.toLong()
                if (index >= start && index < limit) {
                    output[outY * outputWidth + outX] = buffer.get(index.toInt())
                }
            }
        }
        return output
    }

    internal fun sampleSizeFor(width: Int, height: Int, maxEdge: Int = MAX_FRAME_EDGE): Int {
        require(width > 0 && height > 0 && maxEdge > 0)
        var sample = 1
        while (maxOf((width.toLong() + sample - 1L) / sample, (height.toLong() + sample - 1L) / sample) > maxEdge && sample <= (1 shl 29)) {
            sample *= 2
        }
        return sample
    }

    fun decodeLuminance(pixels: ByteArray, width: Int, height: Int): ScannerCodeResult? {
        if (width <= 0 || height <= 0 || width.toLong() * height.toLong() > pixels.size.toLong()) return null
        return try {
            val source = PlanarYUVLuminanceSource(
                pixels, width, height, 0, 0, width, height, false
            )
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val result = MultiFormatReader().apply { setHints(hints) }.decodeWithState(bitmap)
            ScannerCodeResult(result.text, result.barcodeFormat.name)
        } catch (_: NotFoundException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: ArithmeticException) {
            null
        }
    }
}
