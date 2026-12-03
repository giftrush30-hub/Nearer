package com.nearer.app

import org.junit.Assert.assertTrue
import org.junit.Test

class WalletComingSoonCopyTest {
    @Test
    fun walletLandingCopyClearlyAnnouncesFutureAvailability() {
        assertTrue(WalletComingSoonCopy.TITLE.contains("Wallet"))
        assertTrue(WalletComingSoonCopy.STATUS == "COMING SOON")
        assertTrue(WalletComingSoonCopy.HEADLINE.isNotBlank())
        assertTrue(WalletComingSoonCopy.MESSAGE.contains("preparing"))
        assertTrue(WalletComingSoonCopy.FOOTNOTE.contains("future update"))
    }
}
