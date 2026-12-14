package com.nearer.app

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

/**
 * Versioned profile metadata carried only inside NearbyConnectionsTransport's
 * authenticated, encrypted HyperTransfer control channel. Photo bytes deliberately
 * travel through the file-transfer path, never as base64 control metadata.
 */
object NearbyProfileExchangeCodec {
    private const val REQUEST_MAGIC = 0x4E525051 // NRPQ
    private const val RESPONSE_MAGIC = 0x4E525052 // NRPR
    private const val VERSION = 1
    private const val MAX_ID_BYTES = 64
    private const val MAX_NAME_BYTES = 256
    private const val MAX_AVATAR_BYTES = 48
    private const val MAX_BIO_BYTES = 1024
    private const val MAX_PHOTO_TRANSFER_ID_BYTES = 64
    private const val MAX_PACKET_BYTES = 2048

    data class Request(val requestId: String)

    data class Response(
        val requestId: String,
        val displayName: String,
        val avatarId: String,
        val bio: String?,
        val photoVisible: Boolean,
        val photoSaveAllowed: Boolean,
        val photoTransferId: String?
    )

    fun encodeRequest(request: Request): ByteArray {
        validateId(request.requestId)
        return writePacket(REQUEST_MAGIC) { out -> writeString(out, request.requestId, MAX_ID_BYTES) }
    }

    fun decodeRequest(bytes: ByteArray): Request = readPacket(bytes, REQUEST_MAGIC) { input ->
        Request(readString(input, MAX_ID_BYTES).also(::validateId))
    }

    fun encodeResponse(response: Response): ByteArray {
        validateId(response.requestId)
        require(response.displayName.isNotBlank() &&
            response.displayName.toByteArray(Charsets.UTF_8).size <= MAX_NAME_BYTES)
        require(response.avatarId.isNotBlank() &&
            response.avatarId.toByteArray(Charsets.UTF_8).size <= MAX_AVATAR_BYTES)
        require((response.bio?.toByteArray(Charsets.UTF_8)?.size ?: 0) <= MAX_BIO_BYTES)
        require(response.photoVisible || (!response.photoSaveAllowed && response.photoTransferId == null))
        require(response.photoSaveAllowed.not() || response.photoVisible)
        if (response.photoTransferId != null) validateId(response.photoTransferId)
        return writePacket(RESPONSE_MAGIC) { out ->
            writeString(out, response.requestId, MAX_ID_BYTES)
            writeString(out, response.displayName, MAX_NAME_BYTES)
            writeString(out, response.avatarId, MAX_AVATAR_BYTES)
            out.writeBoolean(response.bio != null)
            response.bio?.let { writeString(out, it, MAX_BIO_BYTES) }
            out.writeBoolean(response.photoVisible)
            out.writeBoolean(response.photoSaveAllowed)
            out.writeBoolean(response.photoTransferId != null)
            response.photoTransferId?.let { writeString(out, it, MAX_PHOTO_TRANSFER_ID_BYTES) }
        }
    }

    fun decodeResponse(bytes: ByteArray): Response = readPacket(bytes, RESPONSE_MAGIC) { input ->
        val requestId = readString(input, MAX_ID_BYTES).also(::validateId)
        val name = readString(input, MAX_NAME_BYTES)
        val avatar = readString(input, MAX_AVATAR_BYTES)
        val bio = if (input.readBoolean()) readString(input, MAX_BIO_BYTES) else null
        val photoVisible = input.readBoolean()
        val saveAllowed = input.readBoolean()
        val transferId = if (input.readBoolean()) readString(input, MAX_PHOTO_TRANSFER_ID_BYTES) else null
        Response(requestId, name, avatar, bio, photoVisible, saveAllowed, transferId).also {
            if (it.displayName.isBlank() || it.avatarId.isBlank()) {
                throw IOException("Profile identity fields cannot be blank")
            }
            if (!it.photoVisible && (it.photoSaveAllowed || it.photoTransferId != null) ||
                it.photoSaveAllowed && !it.photoVisible) {
                throw IOException("Profile photo permissions are inconsistent")
            }
            if (it.photoTransferId != null) validateId(it.photoTransferId)
        }
    }

    fun isRequest(bytes: ByteArray): Boolean = hasMagic(bytes, REQUEST_MAGIC)
    fun isResponse(bytes: ByteArray): Boolean = hasMagic(bytes, RESPONSE_MAGIC)

    private fun writePacket(magic: Int, block: (DataOutputStream) -> Unit): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(magic)
            out.writeByte(VERSION)
            block(out)
        }
        return bytes.toByteArray().also { require(it.size <= MAX_PACKET_BYTES) }
    }

    private fun <T> readPacket(bytes: ByteArray, expectedMagic: Int, block: (DataInputStream) -> T): T {
        if (bytes.size !in 5..MAX_PACKET_BYTES) throw IOException("Invalid Nearby profile packet size")
        val input = DataInputStream(ByteArrayInputStream(bytes))
        if (input.readInt() != expectedMagic) throw IOException("Invalid Nearby profile packet")
        if (input.readUnsignedByte() != VERSION) throw IOException("Unsupported Nearby profile version")
        return block(input).also {
            if (input.available() != 0) throw IOException("Unexpected bytes after Nearby profile packet")
        }
    }

    private fun hasMagic(bytes: ByteArray, magic: Int): Boolean =
        bytes.size >= 4 && (((bytes[0].toInt() and 0xff) shl 24) or
            ((bytes[1].toInt() and 0xff) shl 16) or
            ((bytes[2].toInt() and 0xff) shl 8) or
            (bytes[3].toInt() and 0xff)) == magic

    private fun validateId(value: String) {
        require(value.matches(Regex("^[A-Za-z0-9_-]{1,64}$")))
    }

    private fun writeString(out: DataOutputStream, value: String, maxBytes: Int) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        require(bytes.size <= maxBytes)
        out.writeShort(bytes.size)
        out.write(bytes)
    }

    private fun readString(input: DataInputStream, maxBytes: Int): String {
        val size = input.readUnsignedShort()
        if (size > maxBytes) throw IOException("Nearby profile text field is too large")
        val bytes = ByteArray(size)
        input.readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }
}
