package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject

class ChatNotificationPolicyTest {
    @Test fun notifiesOnlyForPersistedNewMessagesWhileBackgrounded() {
        assertTrue(ChatNotificationPolicy.shouldNotify(false, true, true))
        assertFalse(ChatNotificationPolicy.shouldNotify(true, true, true))
        assertFalse(ChatNotificationPolicy.shouldNotify(false, false, true))
        assertFalse(ChatNotificationPolicy.shouldNotify(false, true, false))
    }

    @Test fun internalControlFramesNeverRaiseUserMessageNotifications() {
        assertTrue(ChatNotificationPolicy.isUserVisibleMessageBody("Hello from nearby"))
        assertFalse(ChatNotificationPolicy.isUserVisibleMessageBody(""))
        assertFalse(ChatNotificationPolicy.isUserVisibleMessageBody("NR_TYPING:{\"typing\":true}"))
        assertFalse(ChatNotificationPolicy.isUserVisibleMessageBody("NR_DELETE:{\"messageId\":\"m1\"}"))
        assertFalse(ChatNotificationPolicy.isUserVisibleMessageBody("NR_READ_RECEIPT:{\"messageIds\":[\"m1\"]}"))
        assertTrue(ChatNotificationPolicy.isUserVisibleMessageBody("NR_COMMUNITY:{\"type\":\"group_message\"}"))
        assertFalse(ChatNotificationPolicy.isUserVisibleMessageBody("NR_COMMUNITY:{\"type\":\"group_read_receipt\"}"))
        assertFalse(ChatNotificationPolicy.isUserVisibleMessageBody("NR_COMMUNITY:not-json"))
    }

    @Test fun notificationIdIsStableAndNonNegative() {
        val first = ChatNotificationPolicy.notificationId("message-123")
        assertEquals(first, ChatNotificationPolicy.notificationId("message-123"))
        assertTrue(first > 0)
        assertTrue(ChatNotificationPolicy.notificationId("another-message") >= 0)
    }

    @Test fun groupsOnlyVerifiedSixDigitCommunityMessages() {
        assertEquals("group:123456", ChatNotificationPolicy.conversationId(
            "PEER123", "NR_COMMUNITY:" + JSONObject().put("type", "group_message").put("code", "123456")
        ))
        assertEquals("PEER123", ChatNotificationPolicy.conversationId(
            "PEER123", "NR_COMMUNITY:" + JSONObject().put("type", "group_join").put("code", "123456")
        ))
        assertEquals("PEER123", ChatNotificationPolicy.conversationId("PEER123", "hello"))
    }

}
