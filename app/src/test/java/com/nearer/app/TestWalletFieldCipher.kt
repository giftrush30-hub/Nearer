package com.nearer.app

import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Deterministic key material with randomized IVs, used only by local JVM/Robolectric tests. */
internal class TestWalletFieldCipher : WalletFieldCipher {
    private val key: SecretKey = SecretKeySpec(ByteArray(32) { (it + 1).toByte() }, "AES")
    private val random = SecureRandom()

    override fun encrypt(plaintext: String, associatedData: ByteArray): ByteArray {
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        cipher.updateAAD(associatedData)
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return ByteBuffer.allocate(1 + iv.size + encrypted.size)
            .put(1)
            .put(iv)
            .put(encrypted)
            .array()
    }

    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): String {
        if (ciphertext.size < 29 || ciphertext[0].toInt() != 1) {
            throw GeneralSecurityException("Invalid test ciphertext.")
        }
        val iv = ciphertext.copyOfRange(1, 13)
        val encrypted = ciphertext.copyOfRange(13, ciphertext.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        cipher.updateAAD(associatedData)
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }
}
