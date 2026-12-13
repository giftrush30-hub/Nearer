package com.nearer.app

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Portable, user-password-protected backup envelope.
 *
 * Unlike LocalDataCipher, this format does not depend on an Android Keystore key,
 * so an archive can be restored on a different phone. The server never receives
 * the password or plaintext when callers keep the archive local or share it directly.
 */
internal object EncryptedBackupArchive {
    private val MAGIC = byteArrayOf(0x4E, 0x52, 0x42, 0x4B) // NRBK
    private const val VERSION = 1
    private const val ITERATIONS = 310_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val MIN_PASSWORD_CHARS = 10
    private const val MAX_PASSWORD_CHARS = 128
    const val MAX_PLAINTEXT_BYTES = 16 * 1024 * 1024
    const val MAX_ARCHIVE_BYTES = MAX_PLAINTEXT_BYTES + 128

    fun encrypt(
        plaintext: ByteArray,
        password: CharArray,
        random: SecureRandom = SecureRandom()
    ): ByteArray {
        require(plaintext.isNotEmpty() && plaintext.size <= MAX_PLAINTEXT_BYTES) {
            "Backup data is empty or exceeds the supported size."
        }
        require(password.size in MIN_PASSWORD_CHARS..MAX_PASSWORD_CHARS) {
            "Use a recovery password between 10 and 128 characters."
        }

        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val header = header(salt, iv)
        val key = deriveKey(password, salt)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(header)
            val encrypted = cipher.doFinal(plaintext)
            ByteArrayOutputStream(header.size + encrypted.size).use { bytes ->
                bytes.write(header)
                bytes.write(encrypted)
                bytes.toByteArray()
            }
        } finally {
            key.encoded.fill(0)
        }
    }

    fun decrypt(archive: ByteArray, password: CharArray): ByteArray {
        require(archive.size in (4 + 1 + 4 + SALT_BYTES + IV_BYTES + 16)..MAX_ARCHIVE_BYTES) {
            "This backup file is incomplete or too large."
        }
        require(password.size in MIN_PASSWORD_CHARS..MAX_PASSWORD_CHARS) {
            "Enter the recovery password used when this backup was created."
        }

        val headerLength = 4 + 1 + 4 + SALT_BYTES + IV_BYTES
        val header = archive.copyOfRange(0, headerLength)
        var offset = 0
        for (expected in MAGIC) {
            if (header[offset++] != expected) throw IllegalArgumentException("This is not a NeaRer backup.")
        }
        if ((header[offset++].toInt() and 0xFF) != VERSION) {
            throw IllegalArgumentException("This NeaRer backup version is not supported.")
        }
        val iterations = ((header[offset++].toInt() and 0xFF) shl 24) or
            ((header[offset++].toInt() and 0xFF) shl 16) or
            ((header[offset++].toInt() and 0xFF) shl 8) or
            (header[offset++].toInt() and 0xFF)
        if (iterations != ITERATIONS) throw IllegalArgumentException("This backup uses unsupported security settings.")
        val salt = header.copyOfRange(offset, offset + SALT_BYTES)
        offset += SALT_BYTES
        val iv = header.copyOfRange(offset, offset + IV_BYTES)
        val key = deriveKey(password, salt)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(header)
            cipher.doFinal(archive.copyOfRange(headerLength, archive.size)).also {
                if (it.isEmpty() || it.size > MAX_PLAINTEXT_BYTES) {
                    it.fill(0)
                    throw IllegalArgumentException("The backup contents are invalid.")
                }
            }
        } catch (_: AEADBadTagException) {
            throw IllegalArgumentException("The recovery password is incorrect or the backup was damaged.")
        } finally {
            key.encoded.fill(0)
        }
    }

    private fun header(salt: ByteArray, iv: ByteArray): ByteArray =
        ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { output ->
                output.write(MAGIC)
                output.writeByte(VERSION)
                output.writeInt(ITERATIONS)
                output.write(salt)
                output.write(iv)
            }
            bytes.toByteArray()
        }

    private fun deriveKey(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        return try {
            val material = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
            try {
                SecretKeySpec(material, "AES")
            } finally {
                material.fill(0)
            }
        } finally {
            spec.clearPassword()
        }
    }
}
