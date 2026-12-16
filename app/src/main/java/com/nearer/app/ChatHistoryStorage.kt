package com.nearer.app

import android.content.Context
import org.json.JSONArray

internal interface ChatHistoryCipher {
    fun encrypt(context: Context, plaintext: ByteArray): String
    fun decrypt(context: Context, stored: String): ByteArray?
}

private object AndroidKeystoreChatHistoryCipher : ChatHistoryCipher {
    override fun encrypt(context: Context, plaintext: ByteArray): String =
        LocalDataCipher.encryptChatHistory(context.applicationContext, plaintext)

    override fun decrypt(context: Context, stored: String): ByteArray? =
        LocalDataCipher.decryptChatHistory(context.applicationContext, stored)
}

/**
 * Encrypted-at-rest storage boundary for the local chat timeline.
 *
 * Older releases stored the messages value as plaintext JSON. Reads migrate that
 * legacy value only after encryption succeeds and SharedPreferences confirms the
 * ciphertext commit. An unreadable ciphertext is never replaced with an empty list.
 */
internal object ChatHistoryStorage {
    private const val STORE = "nearer_local"
    private const val KEY = "messages"
    private const val PREFIX = "v1:"

    @Volatile
    internal var cipher: ChatHistoryCipher = AndroidKeystoreChatHistoryCipher

    fun read(context: Context): String? {
        val appContext = context.applicationContext
        val preferences = appContext.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        val stored = preferences.getString(KEY, null)?.takeIf { it.isNotBlank() } ?: return null
        if (stored.startsWith(PREFIX)) {
            val plaintext = cipher.decrypt(appContext, stored)
                ?: throw IllegalStateException("Saved chat history could not be unlocked. The original data was preserved.")
            try {
                val json = plaintext.toString(Charsets.UTF_8)
                JSONArray(json)
                return json
            } finally {
                plaintext.fill(0)
            }
        }

        // Legacy plaintext: validate before migration and never overwrite until the
        // encrypted replacement has been durably committed.
        JSONArray(stored)
        val legacyBytes = stored.toByteArray(Charsets.UTF_8)
        val ciphertext = try {
            cipher.encrypt(appContext, legacyBytes)
        } finally {
            legacyBytes.fill(0)
        }
        check(ciphertext.startsWith(PREFIX)) { "Chat history encryption returned an unsupported format." }
        check(preferences.edit().putString(KEY, ciphertext).commit()) {
            "NeaRer could not securely migrate your saved chat history. The original data was preserved."
        }
        return stored
    }

    fun write(context: Context, json: String): Boolean = try {
        JSONArray(json)
        val appContext = context.applicationContext
        val plaintext = json.toByteArray(Charsets.UTF_8)
        val ciphertext = try {
            cipher.encrypt(appContext, plaintext)
        } finally {
            plaintext.fill(0)
        }
        if (!ciphertext.startsWith(PREFIX)) false
        else appContext.getSharedPreferences(STORE, Context.MODE_PRIVATE)
            .edit().putString(KEY, ciphertext).commit()
    } catch (_: Exception) {
        false
    }

    internal fun resetCipher() {
        cipher = AndroidKeystoreChatHistoryCipher
    }

    internal fun isEncrypted(value: String?): Boolean = value?.startsWith(PREFIX) == true
}
