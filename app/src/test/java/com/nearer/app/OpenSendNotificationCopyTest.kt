package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenSendNotificationCopyTest {
    @Test
    fun preparingNotificationDoesNotClaimThatFilesAreAlreadyBeingShared() {
        assertTrue(OpenSendNotificationCopy.preparing.title.contains("Preparing"))
        assertTrue(OpenSendNotificationCopy.preparing.content.contains("No files are transferring yet"))
        assertFalse(OpenSendNotificationCopy.preparing.title.contains("sharing files", ignoreCase = true))
    }

    @Test
    fun readyNotificationDescribesTheDownloadPageRatherThanAnActiveTransfer() {
        assertTrue(OpenSendNotificationCopy.ready.title.contains("is ready"))
        assertTrue(OpenSendNotificationCopy.ready.content.contains("download"))
        assertTrue(OpenSendNotificationCopy.ready.content.contains("only when someone downloads"))
        assertFalse(OpenSendNotificationCopy.ready.content.contains("transfer in progress", ignoreCase = true))
    }
}
