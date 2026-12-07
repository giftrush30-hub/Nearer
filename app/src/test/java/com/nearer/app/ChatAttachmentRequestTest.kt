package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatAttachmentRequestTest {
    @Test fun removesBlankAndDuplicateUrisWithoutChangingOrder() {
        val request = ChatAttachmentRequest(
            listOf("content://media/1", " ", "content://media/2", "content://media/1"),
            ChatAttachmentOrigin.FILE_PICKER
        )
        assertEquals(listOf("content://media/1", "content://media/2"), request.normalizedUriStrings())
    }

    @Test fun voiceNoteOriginRemainsExplicit() {
        val request = ChatAttachmentRequest(
            listOf("content://audio/1"),
            ChatAttachmentOrigin.VOICE_NOTE
        )
        assertEquals(ChatAttachmentOrigin.VOICE_NOTE, request.origin)
    }
}
