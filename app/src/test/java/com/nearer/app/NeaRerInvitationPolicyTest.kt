package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerInvitationPolicyTest {
    @Test
    fun legacyGithubDestinationIsNotPublishedAsOfficialNeaRerLink() {
        assertTrue(NeaRerInvitationPolicy.OFFICIAL_RELEASES_URL.isBlank())
        assertFalse(NeaRerInvitationPolicy.OFFICIAL_RELEASES_URL.contains("giftrush", ignoreCase = true))
    }

    @Test
    fun invitationRemainsShareableWithoutInventingAnUnconfiguredDownloadUrl() {
        val message = NeaRerInvitationPolicy.invitationText()
        assertTrue(message.contains("Come closer. Join NeaRer"))
        assertFalse(message.contains("github.com", ignoreCase = true))
        assertFalse(message.contains("giftrush", ignoreCase = true))
    }
}
