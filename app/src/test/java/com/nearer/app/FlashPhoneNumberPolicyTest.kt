package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class FlashPhoneNumberPolicyTest {
    @Test
    fun normalizesNigerianLocalAndInternationalFormsToSameNumber() {
        assertEquals("8012345678", FlashPhoneNumberPolicy.normalize("0801 234 5678"))
        assertEquals("8012345678", FlashPhoneNumberPolicy.normalize("+234 801 234 5678"))
        assertEquals("8012345678", FlashPhoneNumberPolicy.normalize("2348012345678"))
    }

    @Test
    fun doesNotCollapseDifferentCountriesToSameLastTenDigits() {
        assertEquals("18012345678", FlashPhoneNumberPolicy.normalize("+1 801 234 5678"))
        assertEquals("448012345678", FlashPhoneNumberPolicy.normalize("+44 8012 345678"))
        assertEquals("18012345678", FlashPhoneNumberPolicy.normalize("18012345678"))
    }

    @Test
    fun leavesOtherNumberLengthsUntruncated() {
        assertEquals("123456789", FlashPhoneNumberPolicy.normalize("123456789"))
        assertEquals("", FlashPhoneNumberPolicy.normalize("+"))
    }
}
