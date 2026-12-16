package com.nearer.app

import android.content.Context
import org.json.JSONArray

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

    fun read(
        context: Context,
        decrypt: (String) -> ByteArray? = { LocalDataCipher.decrypt(context.applicationContext, it) },
        encrypt: (ByteArray) -> String = { LocalDataCipher.encrypt(context.applicationContext, it) }
    ): String? {
        val preferences = context.applicationContext.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        val stored = preferences.getString(KEY, null)?.takeIf { it.isNotBlank() } ?: return null
        if (stored.startsWith(PREFIX)) {
            val plaintext = decrypt(stored)
                ?: throw IllegalStateException("Saved chat history could not be unlocked. The original data was preserved.")
            val json = plaintext.toString(Charsets.UTF_8)
            JSONArray(json)
            return json
        }

        // Legacy plaintext: validate before migration and never overwrite until the
        // encrypted replacement has been durably committed.
        JSONArray(stored)
        val ciphertext = encrypt(stored.toByteArray(Charsets.UTF_8))
        check(ciphertext.startsWith(PREFIX)) { "Chat history encryption returned an unsupported format." }
        check(preferences.edit().putString(KEY, ciphertext).commit()) {
            "NeaRer could not securely migrate your saved chat history. The original data was preserved."
        }
        return stored
    }

    fun write(
        context: Context,
        json: String,
        encrypt: (ByteArray) -> String = { LocalDataCipher.encrypt(context.applicationContext, it) }
    ): Boolean = try {
        JSONArray(json)
        val ciphertext = encrypt(json.toByteArray(Charsets.UTF_8))
        if (!ciphertext.startsWith(PREFIX)) return false
        context.applicationContext.getSharedPreferences(STORE, Context.MODE_PRIVATE)
            .edit().putString(KEY, ciphertext).commit()
    } catch (_: Exception) {
        false
    }

    internal fun isEncrypted(value: String?): Boolean = value?.startsWith(PREFIX) == true
}
