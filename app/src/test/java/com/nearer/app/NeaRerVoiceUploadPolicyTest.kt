package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerVoiceUploadPolicyTest {
    @Test
    fun mapsOnlyAudioTypesAcceptedByNeaRerOnlineStorage() {
        assertEquals("audio/mp4", NeaRerVoiceUploadPolicy.mimeTypeFor("m4a"))
        assertEquals("audio/ogg", NeaRerVoiceUploadPolicy.mimeTypeFor(".opus"))
        assertEquals("audio/mpeg", NeaRerVoiceUploadPolicy.mimeTypeFor("MP3"))
        assertEquals("audio/wav", NeaRerVoiceUploadPolicy.mimeTypeFor("wav"))
        assertEquals("audio/webm", NeaRerVoiceUploadPolicy.mimeTypeFor("webm"))
        assertEquals(null, NeaRerVoiceUploadPolicy.mimeTypeFor("3gp"))
        assertEquals(null, NeaRerVoiceUploadPolicy.mimeTypeFor("aac"))
    }

    @Test
    fun enforcesPrivateChatStorageSizeLimit() {
        assertTrue(NeaRerVoiceUploadPolicy.acceptsByteCount(1))
        assertTrue(NeaRerVoiceUploadPolicy.acceptsByteCount(NeaRerVoiceUploadPolicy.MAX_UPLOAD_BYTES))
        assertFalse(NeaRerVoiceUploadPolicy.acceptsByteCount(0))
        assertFalse(NeaRerVoiceUploadPolicy.acceptsByteCount(NeaRerVoiceUploadPolicy.MAX_UPLOAD_BYTES + 1))
    }
}
