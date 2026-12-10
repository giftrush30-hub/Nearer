package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GiftRushVoiceUploadPolicyTest {
    @Test
    fun mapsOnlyAudioTypesAcceptedByGiftRushChatStorage() {
        assertEquals("audio/mp4", GiftRushVoiceUploadPolicy.mimeTypeFor("m4a"))
        assertEquals("audio/ogg", GiftRushVoiceUploadPolicy.mimeTypeFor(".opus"))
        assertEquals("audio/mpeg", GiftRushVoiceUploadPolicy.mimeTypeFor("MP3"))
        assertEquals("audio/wav", GiftRushVoiceUploadPolicy.mimeTypeFor("wav"))
        assertEquals("audio/webm", GiftRushVoiceUploadPolicy.mimeTypeFor("webm"))
        assertEquals(null, GiftRushVoiceUploadPolicy.mimeTypeFor("3gp"))
        assertEquals(null, GiftRushVoiceUploadPolicy.mimeTypeFor("aac"))
    }

    @Test
    fun enforcesPrivateChatStorageSizeLimit() {
        assertTrue(GiftRushVoiceUploadPolicy.acceptsByteCount(1))
        assertTrue(GiftRushVoiceUploadPolicy.acceptsByteCount(GiftRushVoiceUploadPolicy.MAX_UPLOAD_BYTES))
        assertFalse(GiftRushVoiceUploadPolicy.acceptsByteCount(0))
        assertFalse(GiftRushVoiceUploadPolicy.acceptsByteCount(GiftRushVoiceUploadPolicy.MAX_UPLOAD_BYTES + 1))
    }
}
