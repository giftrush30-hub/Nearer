package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GiftRushRegistrationPolicyTest {
    @Test
    fun acceptsValidGiftRushRegistrationDetails() {
        assertTrue(
            GiftRushRegistrationPolicy.canSubmit(
                fullName = "Ada Example",
                username = "ada_123",
                email = "ada@example.com",
                password = "a-secure-password",
                confirmPassword = "a-secure-password",
                role = "MEMBER",
                termsAccepted = true,
                rulesAccepted = true,
                ageConfirmed = true
            )
        )
    }

    @Test
    fun rejectsInvalidIdentityAndEmailValues() {
        assertFalse(GiftRushRegistrationPolicy.isValidUsername("ab"))
        assertFalse(GiftRushRegistrationPolicy.isValidUsername("name with spaces"))
        assertFalse(GiftRushRegistrationPolicy.isValidUsername("éclair"))
        assertFalse(GiftRushRegistrationPolicy.isValidEmail("not-an-email"))
        assertFalse(GiftRushRegistrationPolicy.isValidEmail("name@localhost"))
    }

    @Test
    fun requiresMatchingStrongPasswordAndAllAcknowledgements() {
        val valid = GiftRushRegistrationPolicy.canSubmit(
            fullName = "Ada Example",
            username = "ada_123",
            email = "ada@example.com",
            password = "a-secure-password",
            confirmPassword = "different-password",
            role = "MEMBER",
            termsAccepted = true,
            rulesAccepted = true,
            ageConfirmed = true
        )
        assertFalse(valid)

        assertFalse(
            GiftRushRegistrationPolicy.canSubmit(
                fullName = "Ada Example",
                username = "ada_123",
                email = "ada@example.com",
                password = "a-secure-password",
                confirmPassword = "a-secure-password",
                role = "MEMBER",
                termsAccepted = true,
                rulesAccepted = false,
                ageConfirmed = true
            )
        )
    }
}
