package com.nearer.app

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

internal data class ScannerCodeResult(
    val text: String,
    val format: String
)

/**
 * Decodes QR codes and common barcodes directly from camera luminance pixels.
 * This uses ZXing's local algorithms only: no network and no AI model.
 */
internal object ScannerCodeDecoder {
    private val hints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to BarcodeFormat.values().toList(),
        DecodeHintType.TRY_HARDER to true
    )

    fun decodeLuminance(pixels: ByteArray, width: Int, height: Int): ScannerCodeResult? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null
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
        }
    }
}
