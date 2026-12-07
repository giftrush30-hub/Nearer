package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceNoteWaveformPolicyTest {
    @Test fun amplitudeIsClampedAndNormalized() {
        assertEquals(0.04f, VoiceNoteWaveformPolicy.normalizeAmplitude(-1), 0.0001f)
        assertEquals(0.04f, VoiceNoteWaveformPolicy.normalizeAmplitude(0), 0.0001f)
        assertEquals(1f, VoiceNoteWaveformPolicy.normalizeAmplitude(32_767), 0.0001f)
        assertEquals(1f, VoiceNoteWaveformPolicy.normalizeAmplitude(Int.MAX_VALUE), 0.0001f)
        assertTrue(VoiceNoteWaveformPolicy.normalizeAmplitude(8_000) in 0.04f..1f)
    }

    @Test fun durationFormattingUsesActualWholeSecondsAndHandlesInvalidValues() {
        assertEquals("0:00", VoiceNoteWaveformPolicy.formatDuration(-1L))
        assertEquals("0:09", VoiceNoteWaveformPolicy.formatDuration(9_999L))
        assertEquals("1:00", VoiceNoteWaveformPolicy.formatDuration(60_000L))
        assertEquals("61:01", VoiceNoteWaveformPolicy.formatDuration(3_661_000L))
    }
    @Test fun appendingKeepsOnlyTheNewestBoundedSamples() {
        val original = (1..VoiceNoteWaveformPolicy.MAX_SAMPLES).map { 0.5f }
        val result = VoiceNoteWaveformPolicy.append(original, 0.9f)
        assertEquals(VoiceNoteWaveformPolicy.MAX_SAMPLES, result.size)
        assertEquals(0.9f, result.last(), 0.0001f)
    }

    @Test fun appendedValuesStayInsideTheDisplayRange() {
        assertEquals(0.04f, VoiceNoteWaveformPolicy.append(emptyList(), -5f).single(), 0.0001f)
        assertEquals(1f, VoiceNoteWaveformPolicy.append(emptyList(), 5f).single(), 0.0001f)
    }
}
