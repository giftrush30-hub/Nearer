package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ScannerDocumentCropEditorTest {
    @Test fun convertsNormalizedEdgeInsetsToPixelBounds() {
        val rect = ScannerCropInsets(0.1f, 0.2f, 0.1f, 0.2f).pixelRect(1000, 500)
        assertEquals(100, rect?.left)
        assertEquals(100, rect?.top)
        assertEquals(900, rect?.right)
        assertEquals(400, rect?.bottom)
    }

    @Test fun rejectsCropThatWouldRemoveMostOfThePage() {
        assertNull(ScannerCropInsets(0.4f, 0f, 0.4f, 0f).pixelRect(1000, 500))
        assertNull(ScannerCropInsets(0f, 0.4f, 0f, 0.4f).pixelRect(1000, 500))
    }

    @Test fun clampsInsetsToSafeRange() {
        val rect = ScannerCropInsets(-1f, 2f, 0f, 0f).pixelRect(1000, 500)
        assertEquals(0, rect?.left)
        assertEquals(225, rect?.top)
    }
}
