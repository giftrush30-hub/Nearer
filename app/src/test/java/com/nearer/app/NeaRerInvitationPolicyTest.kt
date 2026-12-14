package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerInvitationPolicyTest {
    @Test
    fun officialDownloadDestinationIsOptionalAndSecureWhenConfigured() {
        val url = NeaRerInvitationPolicy.OFFICIAL_RELEASES_URL
        assertTrue(url.isBlank() || url.startsWith("https://"))
    }

    @Test
    fun invitationIncludesOnlyAConfiguredNeaRerDownloadDestination() {
        val url = NeaRerInvitationPolicy.OFFICIAL_RELEASES_URL
        val message = NeaRerInvitationPolicy.invitationText()
        assertTrue(message.contains("Come closer. Join NeaRer"))
        if (url.isBlank()) assertFalse(message.contains("https://"))
        else assertTrue(message.contains(url))
    }
}
