package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class ChatPrivacyPolicyTest {
    @Test fun onlyVerifiedUnknownUnblockedPeersBecomeRequests() {
        assertTrue(ChatPrivacyPolicy.shouldCreateContactRequest("peer123", true, emptySet(), emptySet()))
        assertFalse(ChatPrivacyPolicy.shouldCreateContactRequest("peer123", false, emptySet(), emptySet()))
        assertFalse(ChatPrivacyPolicy.shouldCreateContactRequest("peer123", true, setOf("PEER123"), emptySet()))
        assertFalse(ChatPrivacyPolicy.shouldCreateContactRequest("peer123", true, emptySet(), setOf("PEER123")))
        assertFalse(ChatPrivacyPolicy.shouldCreateContactRequest(" ", true, emptySet(), emptySet()))
    }

    @Test fun requestCanOnlyLeavePendingOnce() {
        val request = ChatPrivacyPolicy.ContactRequest("peer123", "A friend", 10L)
        val accepted = ChatPrivacyPolicy.transitionRequest(request, ChatPrivacyPolicy.RequestState.ACCEPTED)
        assertEquals(ChatPrivacyPolicy.RequestState.ACCEPTED, accepted?.state)
        assertNull(ChatPrivacyPolicy.transitionRequest(accepted!!, ChatPrivacyPolicy.RequestState.DECLINED))
        assertNull(ChatPrivacyPolicy.transitionRequest(request, ChatPrivacyPolicy.RequestState.PENDING))
        assertEquals(ChatPrivacyPolicy.RequestState.DECLINED, ChatPrivacyPolicy.transitionRequest(request, ChatPrivacyPolicy.RequestState.DECLINED)?.state)
        assertEquals(ChatPrivacyPolicy.RequestState.BLOCKED, ChatPrivacyPolicy.transitionRequest(request, ChatPrivacyPolicy.RequestState.BLOCKED)?.state)
    }

    @Test fun profileVisibilityIsIndependentForPhotoAndAbout() {
        val rules = ChatPrivacyPolicy.ProfileVisibility(
            photo = ChatPrivacyPolicy.Visibility.CONTACTS,
            about = ChatPrivacyPolicy.Visibility.EVERYONE
        )
        val contacts = setOf("FRIEND123")
        assertTrue(ChatPrivacyPolicy.canViewProfileField(ChatPrivacyPolicy.ProfileField.PHOTO, rules, "OWNER123", "friend123", contacts))
        assertFalse(ChatPrivacyPolicy.canViewProfileField(ChatPrivacyPolicy.ProfileField.PHOTO, rules, "OWNER123", "OTHER123", contacts))
        assertTrue(ChatPrivacyPolicy.canViewProfileField(ChatPrivacyPolicy.ProfileField.ABOUT, rules, "OWNER123", "OTHER123", contacts))
        assertTrue(ChatPrivacyPolicy.canViewProfileField(ChatPrivacyPolicy.ProfileField.PHOTO, rules, "OWNER123", "OWNER123", emptySet()))
    }

    @Test fun profileVisibilityRejectsInvalidIdentityAndHonoursNobody() {
        val nobody = ChatPrivacyPolicy.ProfileVisibility(
            photo = ChatPrivacyPolicy.Visibility.NOBODY,
            about = ChatPrivacyPolicy.Visibility.NOBODY
        )
        assertFalse(ChatPrivacyPolicy.canViewProfileField(
            ChatPrivacyPolicy.ProfileField.PHOTO, nobody, "OWNER123", "FRIEND123", setOf("FRIEND123")
        ))
        assertTrue(ChatPrivacyPolicy.canViewProfileField(
            ChatPrivacyPolicy.ProfileField.ABOUT, nobody, "OWNER123", "OWNER123 ", emptySet()
        ))
        assertFalse(ChatPrivacyPolicy.canViewProfileField(
            ChatPrivacyPolicy.ProfileField.PHOTO, nobody, " ", "FRIEND123", setOf("FRIEND123")
        ))
        assertFalse(ChatPrivacyPolicy.canViewProfileField(
            ChatPrivacyPolicy.ProfileField.ABOUT, nobody, "OWNER123", "FRIEND123\n", setOf("FRIEND123")
        ))
    }

    @Test fun everyoneVisibilityDoesNotDependOnSavedContactState() {
        val everyone = ChatPrivacyPolicy.ProfileVisibility(
            photo = ChatPrivacyPolicy.Visibility.EVERYONE,
            about = ChatPrivacyPolicy.Visibility.EVERYONE
        )
        assertTrue(ChatPrivacyPolicy.canViewProfileField(
            ChatPrivacyPolicy.ProfileField.PHOTO, everyone, "OWNER123", "STRANGER123", emptySet()
        ))
        assertTrue(ChatPrivacyPolicy.canViewProfileField(
            ChatPrivacyPolicy.ProfileField.ABOUT, everyone, "OWNER123", "STRANGER123", emptySet()
        ))
    }

    @Test fun profileShareGateRequiresVerifiedUnblockedStableIdentity() {
        val everyone = ChatPrivacyPolicy.ProfileVisibility(
            photo = ChatPrivacyPolicy.Visibility.EVERYONE,
            about = ChatPrivacyPolicy.Visibility.EVERYONE
        )
        fun allowed(verified: Boolean, viewer: String, blocked: Set<String> = emptySet()) =
            ChatPrivacyPolicy.canShareProfileField(
                ChatPrivacyPolicy.ProfileField.PHOTO, everyone, "OWNER123", viewer,
                verified, emptySet(), blocked
            )

        assertTrue(allowed(true, "STRANGER123"))
        assertFalse(allowed(false, "STRANGER123"))
        assertFalse(allowed(true, "STRANGER123", setOf("stranger123")))
        assertFalse(allowed(true, " "))
        assertFalse(allowed(true, "STRANGER 123"))
    }

    @Test fun profileShareGateAppliesAboutVisibilitySeparately() {
        val rules = ChatPrivacyPolicy.ProfileVisibility(
            photo = ChatPrivacyPolicy.Visibility.EVERYONE,
            about = ChatPrivacyPolicy.Visibility.CONTACTS
        )
        assertTrue(ChatPrivacyPolicy.canShareProfileField(
            ChatPrivacyPolicy.ProfileField.PHOTO, rules, "OWNER123", "STRANGER123",
            true, emptySet(), emptySet()
        ))
        assertFalse(ChatPrivacyPolicy.canShareProfileField(
            ChatPrivacyPolicy.ProfileField.ABOUT, rules, "OWNER123", "STRANGER123",
            true, emptySet(), emptySet()
        ))
        assertTrue(ChatPrivacyPolicy.canShareProfileField(
            ChatPrivacyPolicy.ProfileField.ABOUT, rules, "OWNER123", "FRIEND123",
            true, setOf("FRIEND123"), emptySet()
        ))
    }

    @Test fun disappearingMessageExpiryUsesLocalReceiveTime() {
        val received = 1_000L
        val duration = ChatPrivacyPolicy.ExpiryDuration.AFTER_24_HOURS
        assertFalse(ChatPrivacyPolicy.isExpired(received, duration, received + duration.millis - 1L))
        assertTrue(ChatPrivacyPolicy.isExpired(received, duration, received + duration.millis))
        assertFalse(ChatPrivacyPolicy.isExpired(received, ChatPrivacyPolicy.ExpiryDuration.OFF, Long.MAX_VALUE))
    }

    @Test fun expiryDoesNotOverflowAndRejectsInvalidReceiveTime() {
        assertEquals(Long.MAX_VALUE, ChatPrivacyPolicy.expiresAtMillis(Long.MAX_VALUE - 5L, ChatPrivacyPolicy.ExpiryDuration.AFTER_24_HOURS))
        assertNull(ChatPrivacyPolicy.expiresAtMillis(-1L, ChatPrivacyPolicy.ExpiryDuration.AFTER_24_HOURS))
    }

    @Test fun peerIdentityNormalizationRejectsControlCharactersAndKeepsStableCaseFolding() {
        assertEquals("PEER-123", ChatPrivacyPolicy.normalizePeerId(" peer-123 "))
        assertNull(ChatPrivacyPolicy.normalizePeerId("PEER\\u0000-123"))
        assertNull(ChatPrivacyPolicy.normalizePeerId("PEER\\u007F-123"))
        assertNull(ChatPrivacyPolicy.normalizePeerId("PEER\\n123"))
        assertNull(ChatPrivacyPolicy.normalizePeerId("A".repeat(129)))
    }

    @Test fun aboutTextIsSingleLineBoundedAndFreeOfControlCharacters() {
        assertEquals("Hello NeaRer friends", ChatPrivacyPolicy.normalizeAbout("  Hello\nNeaRer\t friends  "))
        assertEquals("", ChatPrivacyPolicy.normalizeAbout("\u0000\n\t"))
        assertEquals(ChatPrivacyPolicy.MAX_ABOUT_LENGTH,
            ChatPrivacyPolicy.normalizeAbout("A".repeat(200)).length)
    }
}