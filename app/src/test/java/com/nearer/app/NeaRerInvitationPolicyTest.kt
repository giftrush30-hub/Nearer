package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerInvitationPolicyTest {
    @Test
    fun invitationIncludesGitHubProjectAndConfiguredDownloadDestination() {
        val url = NeaRerInvitationPolicy.OFFICIAL_RELEASES_URL
        val message = NeaRerInvitationPolicy.invitationText()
        assertTrue(message.contains("Come closer. Join NeaRer"))
        assertTrue(message.contains(NeaRerInvitationPolicy.GITHUB_REPOSITORY_URL))
        if (url.isBlank()) {
            assertFalse(message.contains("Download the signed NeaRer app from GitHub Releases:"))
        } else {
            assertTrue(message.contains(url))
            assertTrue(message.contains("Download the signed NeaRer app from GitHub Releases:"))
        }
    }
}
