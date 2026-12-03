package com.nearer.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts selected Wallet fields before they enter SQLite.
 *
 * This is field-level protection, not whole-database encryption. Public/local
 * owner IDs, record IDs, amounts, currency and timestamps remain queryable.
 */
internal interface WalletFieldCipher {
    fun encrypt(plaintext: String, associatedData: ByteArray): ByteArray
    fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): String
}

internal class AndroidKeystoreWalletFieldCipher(
    context: Context
) : WalletFieldCipher {
    private val appContext = context.applicationContext
    private val markerFile = File(appContext.noBackupFilesDir, KEY_MARKER_FILE)

    override fun encrypt(plaintext: String, associatedData: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(associatedData)
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        check(iv.size == GCM_IV_BYTES) { "Unexpected Wallet encryption IV size." }
        return ByteBuffer.allocate(1 + iv.size + encrypted.size)
            .put(FORMAT_VERSION)
            .put(iv)
            .put(encrypted)
            .array()
    }

    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): String {
        if (ciphertext.size < 1 + GCM_IV_BYTES + GCM_TAG_BYTES ||
            ciphertext[0] != FORMAT_VERSION
        ) {
            throw GeneralSecurityException("Wallet encrypted field has an unsupported or damaged format.")
        }
        val iv = ciphertext.copyOfRange(1, 1 + GCM_IV_BYTES)
        val encrypted = ciphertext.copyOfRange(1 + GCM_IV_BYTES, ciphertext.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getExistingKeyOrFail(),
            GCMParameterSpec(GCM_TAG_BITS, iv)
        )
        cipher.updateAAD(associatedData)
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey = synchronized(KEY_LOCK) {
        val keyStore = loadKeyStore()
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) {
            ensureMarkerExists()
            existing
        } else {
            if (markerFile.exists()) {
                throw GeneralSecurityException(
                    "The Wallet encryption key is missing. Existing encrypted data is preserved and cannot be reset automatically."
                )
            }

            val generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setRandomizedEncryptionRequired(true)
                    .setUserAuthenticationRequired(false)
                    .build()
            )
            val generated = generator.generateKey()
            try {
                markerFile.writeText(MARKER_CONTENT)
            } catch (failure: Exception) {
                runCatching { loadKeyStore().deleteEntry(KEY_ALIAS) }
                throw GeneralSecurityException("Wallet key state could not be saved safely.", failure)
            }
            generated
        }
    }

    private fun getExistingKeyOrFail(): SecretKey = synchronized(KEY_LOCK) {
        val keyStore = loadKeyStore()
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)
            ?: throw GeneralSecurityException(
                "The Wallet encryption key is unavailable. Encrypted data was not replaced."
            )
    }

    private fun ensureMarkerExists() {
        if (markerFile.exists()) {
            val marker = try {
                markerFile.readText()
            } catch (failure: Exception) {
                throw GeneralSecurityException("Wallet key state could not be read safely.", failure)
            }
            if (marker != MARKER_CONTENT) {
                throw GeneralSecurityException("Wallet key-state marker is damaged. Existing encrypted data was preserved.")
            }
            return
        }
        try {
            markerFile.writeText(MARKER_CONTENT)
        } catch (failure: Exception) {
            throw GeneralSecurityException("Wallet key state could not be verified.", failure)
        }
    }

    private fun loadKeyStore(): KeyStore =
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    companion object {
        // Multiple database/cipher instances can be opened by separate UI coroutines.
        // A process-wide lock prevents simultaneous first-use key generation.
        private val KEY_LOCK = Any()
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "nearer.wallet.fields.aes_gcm.v1"
        private const val KEY_MARKER_FILE = "nearer-wallet-key-v1"
        private const val MARKER_CONTENT = "nearer-wallet-key-v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val FORMAT_VERSION: Byte = 1
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = GCM_TAG_BITS / 8
    }
}
