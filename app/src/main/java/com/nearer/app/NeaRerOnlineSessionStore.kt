package com.nearer.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

internal data class NeaRerOnlineSession(
    val accessToken: String,
    val refreshToken: String
)

/**
 * Stores the optional GiftRush session encrypted with an Android Keystore AES key.
 * Passwords are never persisted. Both rotating session tokens remain encrypted
 * together so an interrupted refresh cannot leave mismatched token pairs.
 */
internal class NeaRerOnlineSessionStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences("nearer_online_session", Context.MODE_PRIVATE)

    fun saveToken(token: String) = saveSession(token, "")

    fun saveSession(accessToken: String, refreshToken: String) {
        require(accessToken.isNotBlank())
        val payload = JSONObject()
            .put("accessToken", accessToken)
            .put("refreshToken", refreshToken)
            .toString()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(payload.toByteArray(Charsets.UTF_8))
        check(
            preferences.edit()
                .putString(KEY_CIPHERTEXT, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .commit()
        ) { "Could not save the encrypted GiftRush session." }
    }

    fun readSession(): NeaRerOnlineSession? {
        val ciphertext = preferences.getString(KEY_CIPHERTEXT, null) ?: return null
        val iv = preferences.getString(KEY_IV, null) ?: return null
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP))
            )
            val plaintext = String(
                cipher.doFinal(Base64.decode(ciphertext, Base64.NO_WRAP)),
                Charsets.UTF_8
            )
            // Older NeaRer builds stored only the access token as raw plaintext.
            val parsed = runCatching { JSONObject(plaintext) }.getOrNull()
            val access = parsed?.optString("accessToken").orEmpty().ifBlank { plaintext }
            val refresh = parsed?.optString("refreshToken").orEmpty()
            access.takeIf { it.isNotBlank() }?.let { NeaRerOnlineSession(it, refresh) }
        }.getOrElse {
            clear()
            null
        }
    }

    fun readToken(): String? = readSession()?.accessToken

    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        // Keep the original Keystore alias internally so existing encrypted online sessions remain readable.
        const val KEY_ALIAS = "nearer.giftrush.online.session.v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_CIPHERTEXT = "token_ciphertext"
        const val KEY_IV = "token_iv"
    }
}
