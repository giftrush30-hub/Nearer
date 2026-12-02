package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioExportOutputValidatorTest {
    @Test fun acceptsVerifiedMp4WithExpectedDimensionsAndDuration() {
        val errors = StudioExportOutputValidator.validate(
            StudioExportOutputFacts(true, 1920, 1080, 12_000L),
            minimumDurationMs = 11_950L,
            expectedHeight = 1080
        )
        assertTrue(errors.isEmpty())
    }

    @Test fun validatesDisplayHeightForRotatedPortraitOutput() {
        val errors = StudioExportOutputValidator.validate(
            StudioExportOutputFacts(true, 1080, 1920, 8_000L, rotationDegrees = 90),
            minimumDurationMs = 8_000L,
            expectedHeight = 1080
        )
        assertTrue(errors.isEmpty())
    }

    @Test fun rejectsWrongContainerMissingDimensionsShortOutputAndWrongQuality() {
        val errors = StudioExportOutputValidator.validate(
            StudioExportOutputFacts(false, 0, 0, 500L),
            minimumDurationMs = 5_000L,
            expectedHeight = 720
        )
        assertEquals(4, errors.size)
    }

    @Test fun acceptsSmallDurationRoundingTolerance() {
        val errors = StudioExportOutputValidator.validate(
            StudioExportOutputFacts(true, 1280, 720, 4_900L),
            minimumDurationMs = 5_000L,
            expectedHeight = 720
        )
        assertTrue(errors.isEmpty())
    }

    @Test fun acceptsExtremeDurationWhenItMeetsTimelineWithoutOverflow() {
        val errors = StudioExportOutputValidator.validate(
            StudioExportOutputFacts(true, 1920, 1080, Long.MAX_VALUE),
            minimumDurationMs = Long.MAX_VALUE,
            expectedHeight = 1080
        )
        assertTrue(errors.isEmpty())
    }

    @Test fun rejectsExtremeDurationThatMissesTimelineBeyondTolerance() {
        val errors = StudioExportOutputValidator.validate(
            StudioExportOutputFacts(true, 1920, 1080, Long.MAX_VALUE - 251L),
            minimumDurationMs = Long.MAX_VALUE,
            expectedHeight = 1080
        )
        assertEquals(listOf("The finished movie is shorter than the edited timeline."), errors)
    }
}
