package com.nearer.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ChatHistoryStorageTest {
    private lateinit var context: Context

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit().clear().commit()
        ChatHistoryStorage.cipher = TestHistoryCipher
    }

    @After fun tearDown() { ChatHistoryStorage.resetCipher() }

    @Test fun migratesLegacyJsonOnlyAfterCiphertextCommit() {
        val legacy = JSONArray().put(org.json.JSONObject().put("id", "m1")).toString()
        val preferences = context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
        preferences.edit().putString("messages", legacy).commit()

        assertEquals(legacy, ChatHistoryStorage.read(context))
        val stored = preferences.getString("messages", null)
        assertTrue(ChatHistoryStorage.isEncrypted(stored))
        assertEquals(legacy, ChatHistoryStorage.read(context))
    }

    @Test fun failedLegacyEncryptionLeavesOriginalPlaintextUntouched() {
        val legacy = JSONArray().put(org.json.JSONObject().put("id", "still-safe")).toString()
        val preferences = context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
        preferences.edit().putString("messages", legacy).commit()
        ChatHistoryStorage.cipher = object : ChatHistoryCipher {
            override fun encrypt(context: Context, plaintext: ByteArray): String =
                throw IllegalStateException("Keystore unavailable")
            override fun decrypt(context: Context, stored: String): ByteArray? = null
        }

        assertThrows(IllegalStateException::class.java) { ChatHistoryStorage.read(context) }
        assertEquals(legacy, preferences.getString("messages", null))
    }

    @Test fun unreadableCiphertextIsPreservedAndNeverReturnedAsEmptyHistory() {
        val preferences = context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
        val ciphertext = "v1:corrupted-data"
        preferences.edit().putString("messages", ciphertext).commit()

        assertThrows(IllegalStateException::class.java) { ChatHistoryStorage.read(context) }
        assertEquals(ciphertext, preferences.getString("messages", null))
    }

    @Test fun writeStoresEncryptedJsonAndCanBeReadBack() {
        val json = JSONArray().put(org.json.JSONObject().put("id", "safe")).toString()
        assertTrue(ChatHistoryStorage.write(context, json))
        assertTrue(ChatHistoryStorage.isEncrypted(
            context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE).getString("messages", null)
        ))
        assertEquals(json, ChatHistoryStorage.read(context))
    }
}

private object TestHistoryCipher : ChatHistoryCipher {
    override fun encrypt(context: Context, plaintext: ByteArray): String =
        "v1:" + java.util.Base64.getEncoder().encodeToString(plaintext)

    override fun decrypt(context: Context, stored: String): ByteArray? =
        if (!stored.startsWith("v1:")) null
        else runCatching { java.util.Base64.getDecoder().decode(stored.removePrefix("v1:")) }.getOrNull()
}
