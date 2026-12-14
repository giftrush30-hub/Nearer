package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class NearbyTransferStatusPolicyTest {
    @Test fun doesNotTreatTransportDeliveryAsVerifiedSave() {
        assertFalse(NearbyTransferStatusPolicy.isVerifiedOutgoingCompletion("File sent to the nearby phone: video.mp4"))
    }

    @Test fun recognizesActualHyperTransferReceiptCompletion() {
        assertTrue(NearbyTransferStatusPolicy.isVerifiedOutgoingCompletion("File sent to the nearby phone and verified: video.mp4"))
        assertTrue(NearbyTransferStatusPolicy.isVerifiedOutgoingCompletion("Verified and saved on the recipient's phone: video.mp4"))
    }

    @Test fun distinguishesTransportSentFromVerifiedSaved() {
        val legacy = "File sent to the nearby phone: video.mp4"
        assertTrue(NearbyTransferStatusPolicy.isTransportOnlyOutgoingCompletion(legacy))
        assertFalse(NearbyTransferStatusPolicy.isVerifiedOutgoingCompletion(legacy))
        val verified = "File sent to the nearby phone and verified: video.mp4"
        assertFalse(NearbyTransferStatusPolicy.isTransportOnlyOutgoingCompletion(verified))
        assertTrue(NearbyTransferStatusPolicy.isVerifiedOutgoingCompletion(verified))
        assertEquals("video.mp4", NearbyTransferStatusPolicy.outgoingCompletionFileName(legacy))
        assertEquals("video.mp4", NearbyTransferStatusPolicy.outgoingCompletionFileName(verified))
        assertNull(NearbyTransferStatusPolicy.outgoingCompletionFileName("Sending video.mp4 • 100%"))
        assertNull(NearbyTransferStatusPolicy.outgoingCompletionFileName("Nearby file transfer paused. Reconnect to resume."))
    }

    @Test fun hidesOldCompletionWhileAnotherTransferIsLive() {
        val completed = "File sent to the nearby phone and verified: video.mp4"
        assertNull(NearbyTransferStatusPolicy.outgoingCompletionFileNameIfIdle(completed, hasLiveTransfer = true))
        assertEquals("video.mp4", NearbyTransferStatusPolicy.outgoingCompletionFileNameIfIdle(completed, hasLiveTransfer = false))
    }

    @Test fun doesNotTreatProgressOrRetryAsCompletion() {
        assertFalse(NearbyTransferStatusPolicy.isVerifiedOutgoingCompletion("Sending video.mp4 • 100%"))
        assertFalse(NearbyTransferStatusPolicy.isVerifiedOutgoingCompletion("The recipient could not verify the file. NeaRer is retrying safely…"))
        assertFalse(NearbyTransferStatusPolicy.isVerifiedOutgoingCompletion("Nearby file transfer paused. Reconnect to the same phone to resume."))
    }
}
