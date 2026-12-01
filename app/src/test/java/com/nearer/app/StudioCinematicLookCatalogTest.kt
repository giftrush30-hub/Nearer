package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioCinematicLookCatalogTest {
    @Test fun includesBeginnerReadyMadeLooksAndActionEffects() {
        assertTrue(StudioCinematicLookCatalog.all.size >= 8)
        assertNotNull(StudioCinematicLookCatalog.find("cinema"))
        assertEquals(StudioParticlePreset.SPARKS, StudioCinematicLookCatalog.find("blockbuster")?.particlePreset)
        assertEquals(StudioParticlePreset.LIGHTNING, StudioCinematicLookCatalog.find("night")?.particlePreset)
        assertEquals(StudioParticlePreset.EXPLOSION, StudioCinematicLookCatalog.find("impact")?.particlePreset)
    }

    @Test fun allLookValuesStayWithinExistingRendererRanges() {
        StudioCinematicLookCatalog.all.forEach { look ->
            assertTrue(look.brightness in -0.5f..0.5f)
            assertTrue(look.contrast in -0.5f..0.5f)
            assertTrue(look.saturation in -50f..50f)
        }
    }
}
