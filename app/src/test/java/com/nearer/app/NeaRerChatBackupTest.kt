package com.nearer.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NeaRerChatBackupTest {
    private lateinit var context: Context
    private val password = "correct-horse-battery".toCharArray()

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE).edit().clear().commit()
        ChatHistoryStorage.cipher = TestChatHistoryCipher
    }

    @After fun tearDown() { ChatHistoryStorage.resetCipher() }

    @Test fun backupRestoresPortableChatHistoryAndPreservesCurrentMessages() {
        val preferences = context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
        preferences.edit().putString("messages", JSONArray().put(message("old")).toString()).commit()
        val archive = NeaRerChatBackup.create(context, password)
        assertEquals(true, ChatHistoryStorage.isEncrypted(preferences.getString("messages", null)))
        preferences.edit().putString("messages", JSONArray().put(message("new")).toString()).commit()

        val result = NeaRerChatBackup.restore(context, archive, password)
        val restored = JSONArray(ChatHistoryStorage.read(context) ?: "[]")

        assertEquals(1, result.restoredCount)
        assertEquals(2, result.totalCount)
        assertEquals("old", restored.getJSONObject(0).getString("id"))
        assertEquals("new", restored.getJSONObject(1).getString("id"))
    }

    @Test fun localVersionWinsWhenMessageIdsConflict() {
        val preferences = context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
        preferences.edit().putString("messages", JSONArray().put(message("same", "local")).toString()).commit()
        val imported = EncryptedBackupArchive.encrypt(
            JSONObject().put("format", "nearer-chat-backup").put("version", 1)
                .put("messages", JSONArray().put(message("same", "backup")))
                .toString().toByteArray(), password
        )
        NeaRerChatBackup.restore(context, imported, password)
        assertEquals("local", JSONArray(ChatHistoryStorage.read(context) ?: "[]").getJSONObject(0).getString("body"))
    }

    @Test fun wrongPasswordDoesNotChangeLocalHistory() {
        val preferences = context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
        val original = JSONArray().put(message("safe")).toString()
        preferences.edit().putString("messages", original).commit()
        val archive = NeaRerChatBackup.create(context, password)
        assertThrows(IllegalArgumentException::class.java) {
            NeaRerChatBackup.restore(context, archive, "wrong-password-value".toCharArray())
        }
        assertEquals(original, ChatHistoryStorage.read(context))
    }

    @Test fun invalidArchiveDoesNotChangeLocalHistory() {
        val preferences = context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
        val original = JSONArray().put(message("safe")).toString()
        preferences.edit().putString("messages", original).commit()
        val badPayload = JSONObject().put("format", "nearer-chat-backup").put("version", 1)
            .put("messages", JSONArray().put(JSONObject().put("id", "bad")))
        val archive = EncryptedBackupArchive.encrypt(badPayload.toString().toByteArray(), password)
        assertThrows(IllegalArgumentException::class.java) {
            NeaRerChatBackup.restore(context, archive, password)
        }
        assertEquals(original, preferences.getString("messages", null))
    }

    @Test fun validBackupCanRecoverWhenLocalHistoryCannotBeUnlocked() {
        val preferences = context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
        val unreadable = "v1:corrupted-ciphertext"
        preferences.edit().putString("messages", unreadable).commit()
        val imported = EncryptedBackupArchive.encrypt(
            JSONObject().put("format", "nearer-chat-backup").put("version", 1)
                .put("messages", JSONArray().put(message("recovered", "Restored safely")))
                .toString().toByteArray(), password
        )

        val result = NeaRerChatBackup.restore(context, imported, password)

        assertEquals(1, result.restoredCount)
        assertEquals(unreadable, preferences.getString("messages_recovery_backup", null))
        assertEquals("recovered", JSONArray(ChatHistoryStorage.read(context) ?: "[]")
            .getJSONObject(0).getString("id"))
    }

    @Test fun backupExcludesOtherLocalPreferences() {
        val preferences = context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
        preferences.edit().putString("access_token", "must-not-export")
            .putString("messages", JSONArray().put(message("one")).toString()).commit()
        val plaintext = EncryptedBackupArchive.decrypt(NeaRerChatBackup.create(context, password), password)
        val json = JSONObject(plaintext.toString(Charsets.UTF_8))
        assertEquals("nearer-chat-backup", json.getString("format"))
        assertEquals(1, json.getJSONArray("messages").length())
        assertEquals(false, json.has("access_token"))
    }

    private fun message(id: String, body: String = "Hello"): JSONObject = JSONObject()
        .put("id", id).put("body", body).put("outgoing", true).put("delivery", "Sent")
        .put("timestamp", 123456789L).put("conversationId", "peer-1")
        .put("conversationName", "Friend")
}


private object TestChatHistoryCipher : ChatHistoryCipher {
    override fun encrypt(context: Context, plaintext: ByteArray): String =
        "v1:" + java.util.Base64.getEncoder().encodeToString(plaintext)

    override fun decrypt(context: Context, stored: String): ByteArray? =
        runCatching { java.util.Base64.getDecoder().decode(stored.removePrefix("v1:")) }
            .getOrNull()
            ?.takeIf { stored.startsWith("v1:") }
}
