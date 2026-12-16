package com.nearer.app

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom

/** Transfer offer and approval messages carried inside the authenticated Nearby control channel. */
object HyperTransferTcpOfferCodec {
    private const val LEGACY_OFFER_MAGIC = 0x4E524F31 // NRO1
    private const val LEGACY_DECISION_MAGIC = 0x4E524431 // NRD1
    private const val OFFER_MAGIC = 0x4E524F32 // NRO2
    private const val DECISION_MAGIC = 0x4E524432 // NRD2
    private const val VERSION = 2
    private const val MAX_NAME_BYTES = 512
    private const val MAX_TRANSFER_ID_BYTES = 64
    private const val SHA256_BYTES = 64
    private const val NONCE_BYTES = 32

    data class Offer(
        val transferId: String, val name: String, val sizeBytes: Long, val sha256: String,
        val nonce: String = newNonce()
    )
    data class Decision(val transferId: String, val nonce: String, val offerDigest: String, val accepted: Boolean)

    fun decisionFor(offer: Offer, accepted: Boolean) =
        Decision(offer.transferId.lowercase(), offer.nonce.lowercase(), fingerprint(offer), accepted)

    fun fingerprint(offer: Offer): String =
        MessageDigest.getInstance("SHA-256").digest(encodeOffer(offer))
            .joinToString("") { "%02x".format(it) }

    private fun newNonce(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun encodeOffer(offer: Offer): ByteArray {
        validate(offer)
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeInt(OFFER_MAGIC)
            output.writeByte(VERSION)
            writeString(output, offer.transferId.lowercase(), MAX_TRANSFER_ID_BYTES)
            writeString(output, offer.nonce.lowercase(), NONCE_BYTES)
            writeString(output, offer.name, MAX_NAME_BYTES)
            output.writeLong(offer.sizeBytes)
            writeString(output, offer.sha256.lowercase(), SHA256_BYTES)
        }
        return bytes.toByteArray()
    }

    fun decodeOffer(bytes: ByteArray): Offer {
        val input = DataInputStream(ByteArrayInputStream(bytes))
        if (input.readInt() != OFFER_MAGIC) throw IOException("Invalid HyperTransfer offer")
        if (input.readUnsignedByte() != VERSION) throw IOException("Unsupported HyperTransfer offer version")
        val transferId = readString(input, MAX_TRANSFER_ID_BYTES)
        val nonce = readString(input, NONCE_BYTES)
        val name = readString(input, MAX_NAME_BYTES)
        val size = input.readLong()
        val hash = readString(input, SHA256_BYTES)
        val offer = Offer(transferId, name, size, hash, nonce)
        if (input.available() != 0) throw IOException("Unexpected bytes after HyperTransfer offer")
        try { validate(offer) } catch (error: IllegalArgumentException) {
            throw IOException("Invalid HyperTransfer offer fields", error)
        }
        return offer
    }

    fun encodeDecision(decision: Decision): ByteArray {
        require(decision.transferId.matches(Regex("^[a-fA-F0-9]{64}$")))
        require(decision.nonce.matches(Regex("^[a-fA-F0-9]{32}$")))
        require(decision.offerDigest.matches(Regex("^[a-fA-F0-9]{64}$")))
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeInt(DECISION_MAGIC)
            output.writeByte(VERSION)
            writeString(output, decision.transferId.lowercase(), MAX_TRANSFER_ID_BYTES)
            writeString(output, decision.nonce.lowercase(), NONCE_BYTES)
            writeString(output, decision.offerDigest.lowercase(), SHA256_BYTES)
            output.writeBoolean(decision.accepted)
        }
        return bytes.toByteArray()
    }

    fun decodeDecision(bytes: ByteArray): Decision {
        val input = DataInputStream(ByteArrayInputStream(bytes))
        if (input.readInt() != DECISION_MAGIC) throw IOException("Invalid HyperTransfer decision")
        if (input.readUnsignedByte() != VERSION) throw IOException("Unsupported HyperTransfer decision version")
        val decision = Decision(readString(input, MAX_TRANSFER_ID_BYTES), readString(input, NONCE_BYTES), readString(input, SHA256_BYTES), input.readBoolean())
        if (input.available() != 0 || !decision.transferId.matches(Regex("^[a-fA-F0-9]{64}$")) || !decision.nonce.matches(Regex("^[a-fA-F0-9]{32}$")) || !decision.offerDigest.matches(Regex("^[a-fA-F0-9]{64}$")) ) {
            throw IOException("Invalid HyperTransfer decision fields")
        }
        return decision
    }

    fun isLegacyMessage(bytes: ByteArray): Boolean = bytes.size >= 4 &&
        (readMagic(bytes) == LEGACY_OFFER_MAGIC || readMagic(bytes) == LEGACY_DECISION_MAGIC)

    fun isOffer(bytes: ByteArray): Boolean = bytes.size >= 4 && readMagic(bytes) == OFFER_MAGIC
    fun isDecision(bytes: ByteArray): Boolean = bytes.size >= 4 && readMagic(bytes) == DECISION_MAGIC

    private fun readMagic(bytes: ByteArray): Int =
        ((bytes[0].toInt() and 0xff) shl 24) or
            ((bytes[1].toInt() and 0xff) shl 16) or
            ((bytes[2].toInt() and 0xff) shl 8) or
            (bytes[3].toInt() and 0xff)

    private fun validate(offer: Offer) {
        require(offer.transferId.matches(Regex("^[a-fA-F0-9]{64}$")))
        require(offer.name.isNotBlank() && offer.name.toByteArray(Charsets.UTF_8).size <= MAX_NAME_BYTES)
        require(offer.sizeBytes >= 0L)
        require(offer.nonce.matches(Regex("^[a-fA-F0-9]{32}$")))
        require(offer.name != "." && offer.name != ".." && !offer.name.contains("/") && !offer.name.contains(92.toChar()))
        require(offer.name.none { it.code < 32 || it.code == 127 })
        require(offer.sha256.matches(Regex("^[a-fA-F0-9]{64}$")))
    }

    private fun writeString(output: DataOutputStream, value: String, maximum: Int) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        require(bytes.isNotEmpty() && bytes.size <= maximum)
        output.writeShort(bytes.size)
        output.write(bytes)
    }

    private fun readString(input: DataInputStream, maximum: Int): String {
        val length = input.readUnsignedShort()
        if (length !in 1..maximum) throw IOException("Invalid HyperTransfer text length")
        val bytes = ByteArray(length)
        input.readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }
}
