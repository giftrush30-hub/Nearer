package com.nearer.app

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OnlineVoiceNoteQueueTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun queuedRecordingSurvivesQueueRecreationAndCanBeRemoved() {
        val source = File(context.cacheDir, "source-online-voice.m4a").apply {
            writeBytes(ByteArray(4096) { (it % 127).toByte() })
        }
        val firstQueue = OnlineVoiceNoteQueue(context)
        val item = firstQueue.enqueue(Uri.fromFile(source), "conversation-123", 14, "account-abc")

        assertTrue(firstQueue.fileFor(item, "account-abc").isFile)
        assertEquals(4096L, firstQueue.fileFor(item, "account-abc").length())

        val recreatedQueue = OnlineVoiceNoteQueue(context)
        val restored = recreatedQueue.list().single()
        assertEquals(item.id, restored.id)
        assertEquals("conversation-123", restored.conversationId)
        assertEquals("account-abc", restored.accountId)
        assertEquals(1, recreatedQueue.listForAccount("account-abc").size)
        assertTrue(recreatedQueue.listForAccount("another-account").isEmpty())
        assertEquals(14, restored.durationSeconds)
        assertTrue(recreatedQueue.fileFor(restored, "account-abc").isFile)
        runCatching { recreatedQueue.fileFor(restored, "another-account") }.onSuccess {
            throw AssertionError("A different account must not read this queued recording.")
        }

        assertTrue(recreatedQueue.remove(restored.id))
        assertTrue(recreatedQueue.list().isEmpty())
        assertFalse(File(context.filesDir, "nearer_online_voice_outbox/${item.fileName}").exists())
        source.delete()
    }

    @Test
    fun rejectsInvalidConversationAndDuration() {
        val source = File(context.cacheDir, "invalid-online-voice.m4a").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val queue = OnlineVoiceNoteQueue(context)

        runCatching { queue.enqueue(Uri.fromFile(source), "", 5, "account-abc") }.onSuccess {
            throw AssertionError("Blank conversation ID should be rejected.")
        }
        runCatching { queue.enqueue(Uri.fromFile(source), "conversation-123", 0, "account-abc") }.onSuccess {
            throw AssertionError("Invalid duration should be rejected.")
        }
        assertTrue(queue.list().isEmpty())
        source.delete()
    }
}
