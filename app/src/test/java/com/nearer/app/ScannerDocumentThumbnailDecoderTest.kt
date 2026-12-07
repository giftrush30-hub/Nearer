package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ScannerDocumentThumbnailDecoderTest {
    @Test
    fun largeScannedPagesAreDownsampledToSmallPreviews() {
        assertEquals(16, ScannerDocumentThumbnailDecoder.sampleSizeFor(4000, 3000))
        assertEquals(4, ScannerDocumentThumbnailDecoder.sampleSizeFor(720, 1280))
        assertEquals(1, ScannerDocumentThumbnailDecoder.sampleSizeFor(320, 240))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidImageDimensions() {
        ScannerDocumentThumbnailDecoder.sampleSizeFor(0, 100)
    }
}
