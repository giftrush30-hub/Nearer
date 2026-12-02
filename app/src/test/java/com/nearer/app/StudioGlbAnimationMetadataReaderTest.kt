package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioGlbAnimationMetadataReaderTest {
    @Test
    fun readsAnimationNamesAndDurationsFromSamplerInputAccessors() {
        val json = """{
            "accessors": [
                {"min":[0.0],"max":[2.5]},
                {"min":[0.0],"max":[1.25]}
            ],
            "animations": [
                {"name":"Run","samplers":[{"input":0,"output":0}]},
                {"name":"Jump","samplers":[{"input":1,"output":1}]}
            ]
        }"""
        val result = StudioGlbAnimationMetadataReader.read(json)

        assertTrue(result.errors.toString(), result.isValid)
        assertEquals(
            listOf(StudioGlbAnimationMetadata("Run", 2_500L), StudioGlbAnimationMetadata("Jump", 1_250L)),
            result.animations
        )
    }

    @Test
    fun assignsTheSameFallbackNamesUsedByTheFilamentRenderer() {
        val json = """{
            "accessors":[{"max":[0.75]}],
            "animations":[{"samplers":[{"input":0,"output":0}]}]
        }"""
        val result = StudioGlbAnimationMetadataReader.read(json)
        assertTrue(result.isValid)
        assertEquals("Animation 1", result.animations.single().name)
        assertEquals(750L, result.animations.single().durationMs)
    }

    @Test
    fun rejectsDuplicateNamesAndMissingInputRanges() {
        val json = """{
            "accessors":[{"max":[1.0]}],
            "animations":[
                {"name":"Walk","samplers":[{"input":0,"output":0}]},
                {"name":"Walk","samplers":[{"input":0,"output":0}]},
                {"name":"Broken","samplers":[{"input":9,"output":0}]}
            ]
        }"""
        val result = StudioGlbAnimationMetadataReader.read(json)
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("duplicate animation name") })
        assertTrue(result.errors.any { it.contains("input-time accessor") })
    }

    @Test
    fun emptyAnimationArrayIsAValidStaticModel() {
        val result = StudioGlbAnimationMetadataReader.read("""{"accessors":[],"animations":[]}""")
        assertTrue(result.isValid)
        assertTrue(result.animations.isEmpty())
    }
}
