package com.nearer.app

import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64

internal data class StudioGlbTextureMemoryEstimate(
    val textureCount: Int,
    val decodedBytes: Long,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

/**
 * Conservative upper-bound estimate for resident RGBA8 texture storage.
 *
 * Core glTF images are PNG/JPEG. KTX2 and WebP dimensions are also recognized. A full mip-chain
 * allowance (4/3) is included even when the runtime does not generate every mip level. Unknown
 * encodings fail closed rather than allowing an unbounded native allocation.
 */
internal object StudioGlbTextureMemoryEstimator {
    // Aggregate across the entire actor roster before any Filament asset is created.
    const val MAX_TOTAL_DECODED_BYTES = 192L * 1024L * 1024L
    private const val MAX_DIMENSION = 16_384
    private const val GLB_MAGIC = 0x46546C67
    private const val JSON_CHUNK = 0x4E4F534A
    private const val BIN_CHUNK = 0x004E4942

    fun estimate(bytes: ByteArray): StudioGlbTextureMemoryEstimate {
        val root = parseGlbJson(bytes) ?: return invalid("The GLB texture metadata could not be read.")
        val images = root.optJSONArray("images") ?: return StudioGlbTextureMemoryEstimate(0, 0L, emptyList())
        val bufferViews = root.optJSONArray("bufferViews") ?: JSONArray()
        val bin = findBinaryChunk(bytes)
        var total = 0L
        var count = 0
        val errors = mutableListOf<String>()

        for (index in 0 until images.length()) {
            val image = images.optJSONObject(index)
            if (image == null) {
                errors += "GLB image ${index + 1} has invalid metadata."
                continue
            }
            val payloadResult = runCatching {
                val uri = image.optString("uri", "")
                when {
                    uri.startsWith("data:", ignoreCase = true) -> decodeDataUri(uri)
                    image.has("bufferView") -> {
                        val viewIndex = image.optInt("bufferView", -1)
                        require(viewIndex in 0 until bufferViews.length()) { "image references an invalid bufferView" }
                        val view = bufferViews.getJSONObject(viewIndex)
                        require(view.optInt("buffer", 0) == 0) { "image references a non-GLB buffer" }
                        val offset = view.optLong("byteOffset", 0L)
                        val length = view.optLong("byteLength", -1L)
                        require(offset >= 0L && length > 0L && offset <= Int.MAX_VALUE && length <= Int.MAX_VALUE) {
                            "image bufferView has invalid bounds"
                        }
                        val range = bin ?: error("GLB has no embedded binary chunk for its image")
                        require(offset + length <= range.second.toLong()) { "image bufferView exceeds the binary chunk" }
                        bytes.copyOfRange(range.first + offset.toInt(), range.first + offset.toInt() + length.toInt())
                    }
                    else -> error("image has no embedded data")
                }
            }
            val payload = payloadResult.getOrNull()
            if (payload == null) {
                errors += "GLB image ${index + 1}: ${payloadResult.exceptionOrNull()?.message ?: "cannot inspect embedded image"}."
                continue
            }
            val dimensions = readDimensions(payload)
            if (dimensions == null) {
                errors += "GLB image ${index + 1} uses an unsupported or malformed image encoding."
                continue
            }
            val (width, height) = dimensions
            if (width !in 1..MAX_DIMENSION || height !in 1..MAX_DIMENSION) {
                errors += "GLB image ${index + 1} exceeds the supported ${MAX_DIMENSION}px texture dimension."
                continue
            }
            val baseBytes = width.toLong() * height.toLong() * 4L
            val withMipAllowance = baseBytes + (baseBytes + 2L) / 3L
            if (Long.MAX_VALUE - total < withMipAllowance) {
                errors += "GLB decoded texture memory estimate overflowed."
                continue
            }
            total += withMipAllowance
            count++
        }
        return StudioGlbTextureMemoryEstimate(count, total, errors)
    }

    fun validateAggregate(totalBytes: Long): String? = when {
        totalBytes < 0L -> "Decoded texture memory estimate cannot be negative."
        totalBytes > MAX_TOTAL_DECODED_BYTES ->
            "The combined 3D characters exceed Studio's 192 MiB decoded-texture budget. Use smaller textures or fewer characters."
        else -> null
    }

    private fun parseGlbJson(bytes: ByteArray): JSONObject? = runCatching {
        require(bytes.size >= 20)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(buffer.int == GLB_MAGIC && buffer.int == 2)
        require((buffer.int.toLong() and 0xFFFF_FFFFL) == bytes.size.toLong())
        val length = buffer.int
        val type = buffer.int
        require(type == JSON_CHUNK && length >= 0 && length <= buffer.remaining())
        val json = ByteArray(length)
        buffer.get(json)
        JSONObject(json.toString(Charsets.UTF_8).trim())
    }.getOrNull()

    private fun findBinaryChunk(bytes: ByteArray): Pair<Int, Int>? = runCatching {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.position(12)
        while (buffer.remaining() >= 8) {
            val length = buffer.int
            val type = buffer.int
            val start = buffer.position()
            require(length >= 0 && length <= buffer.remaining())
            if (type == BIN_CHUNK) return start to length
            buffer.position(start + length)
        }
        null
    }.getOrNull()

    private fun decodeDataUri(uri: String): ByteArray {
        val comma = uri.indexOf(',')
        require(comma > 5 && uri.substring(0, comma).contains(";base64", ignoreCase = true)) {
            "only base64-embedded image data is supported"
        }
        return Base64.getDecoder().decode(uri.substring(comma + 1))
    }

    private fun readDimensions(data: ByteArray): Pair<Int, Int>? {
        if (data.size >= 24 &&
            data.copyOfRange(0, 8).contentEquals(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10))) {
            val buffer = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
            return buffer.getInt(16) to buffer.getInt(20)
        }
        if (data.size >= 12 && data.copyOfRange(0, 4).contentEquals(byteArrayOf(0xAB.toByte(), 0x4B, 0x54, 0x58)) &&
            data.copyOfRange(4, 8).contentEquals(byteArrayOf(0x20, 0x32, 0x30, 0xBB.toByte()))) {
            val buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
            if (data.size < 28) return null
            return buffer.getInt(20) to buffer.getInt(24)
        }
        if (data.size >= 30 && String(data, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(data, 8, 4, Charsets.US_ASCII) == "WEBP") {
            when (String(data, 12, 4, Charsets.US_ASCII)) {
                "VP8X" -> {
                    val w = 1 + u24le(data, 24)
                    val h = 1 + u24le(data, 27)
                    return w to h
                }
                "VP8L" -> if (data.size >= 25 && data[20] == 0x2f.toByte()) {
                    val b1 = data[21].toInt() and 0xff
                    val b2 = data[22].toInt() and 0xff
                    val b3 = data[23].toInt() and 0xff
                    val b4 = data[24].toInt() and 0xff
                    return (1 + b1 + ((b2 and 0x3f) shl 8)) to
                        (1 + ((b2 ushr 6) or (b3 shl 2) or ((b4 and 0x0f) shl 10)))
                }
                "VP8 " -> if (data.size >= 30 &&
                    data[23] == 0x9d.toByte() && data[24] == 0x01.toByte() && data[25] == 0x2a.toByte()) {
                    val width = ((data[27].toInt() and 0x3f) shl 8) or (data[26].toInt() and 0xff)
                    val height = ((data[29].toInt() and 0x3f) shl 8) or (data[28].toInt() and 0xff)
                    return width to height
                }
            }
        }
        if (data.size >= 4 && data[0] == 0xff.toByte() && data[1] == 0xd8.toByte()) {
            var offset = 2
            while (offset + 4 <= data.size) {
                if (data[offset] != 0xff.toByte()) { offset++; continue }
                while (offset < data.size && data[offset] == 0xff.toByte()) offset++
                if (offset >= data.size) break
                val marker = data[offset].toInt() and 0xff
                offset++
                if (marker == 0xd8 || marker == 0xd9 || marker in 0xd0..0xd7 || marker == 0x01) continue
                if (offset + 2 > data.size) break
                val segmentLength = ((data[offset].toInt() and 0xff) shl 8) or (data[offset + 1].toInt() and 0xff)
                if (segmentLength < 2 || offset + segmentLength > data.size) break
                if (marker in setOf(0xc0, 0xc1, 0xc2, 0xc3, 0xc5, 0xc6, 0xc7, 0xc9, 0xca, 0xcb, 0xcd, 0xce, 0xcf)) {
                    if (segmentLength < 7) return null
                    val height = ((data[offset + 3].toInt() and 0xff) shl 8) or (data[offset + 4].toInt() and 0xff)
                    val width = ((data[offset + 5].toInt() and 0xff) shl 8) or (data[offset + 6].toInt() and 0xff)
                    return width to height
                }
                offset += segmentLength
            }
        }
        return null
    }

    private fun u24le(data: ByteArray, offset: Int): Int =
        (data[offset].toInt() and 0xff) or
            ((data[offset + 1].toInt() and 0xff) shl 8) or
            ((data[offset + 2].toInt() and 0xff) shl 16)

    private fun invalid(message: String) = StudioGlbTextureMemoryEstimate(0, 0L, listOf(message))
}
