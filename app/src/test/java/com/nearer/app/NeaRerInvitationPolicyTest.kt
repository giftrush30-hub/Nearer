package com.nearer.app

import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerInvitationPolicyTest {
    @Test
    fun officialDownloadDestinationIsSecureAndPointsToNeaRerReleases() {
        val url = NeaRerInvitationPolicy.OFFICIAL_RELEASES_URL
        assertTrue(url.startsWith("https://"))
        assertTrue(url.contains("github.com/giftrush30-hub/Nearer/releases"))
    }

    @Test
    fun invitationIncludesTheOfficialDownloadDestination() {
        val message = NeaRerInvitationPolicy.invitationText()
        assertTrue(message.contains("Come closer. Join NeaRer"))
        assertTrue(message.contains(NeaRerInvitationPolicy.OFFICIAL_RELEASES_URL))
    }
}
