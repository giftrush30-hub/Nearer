package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class ScannerSoundAnalyzerTest {
    @Test fun silenceHasNoPitchAndVeryLowLevel() {
        val result = ScannerSoundAnalyzer.analyze(ShortArray(16000), 16000)
        assertNull(result.estimatedFrequencyHz)
        assertEquals(-120f, result.levelDbfs, 0.1f)
    }
    @Test fun oneKilohertzToneGetsReasonableRoughPitchEstimate() {
        val samples = ShortArray(16000) { index -> (sin(2.0 * PI * 1000.0 * index / 16000.0) * 12000).toInt().toShort() }
        val result = ScannerSoundAnalyzer.analyze(samples, 16000)
        assertNotNull(result.estimatedFrequencyHz)
        assertTrue(kotlin.math.abs(result.estimatedFrequencyHz!! - 1000f) < 35f)
        assertTrue(result.peak in 0.3f..0.5f)
    }
    @Test(expected = IllegalArgumentException::class)
    fun invalidSampleRateIsRejected() { ScannerSoundAnalyzer.analyze(shortArrayOf(1, 2), 0) }
}
