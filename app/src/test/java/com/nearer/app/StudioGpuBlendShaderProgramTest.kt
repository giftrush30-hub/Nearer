package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class StudioGpuBlendShaderProgramTest {
    @Test fun exposesStableModeCodesMatchingPlanner() {
        assertEquals(StudioGpuBlendModeCode.NORMAL, StudioGpuBlendShaderProgram.MODE_NORMAL)
        assertEquals(StudioGpuBlendModeCode.ADD, StudioGpuBlendShaderProgram.MODE_ADD)
        assertEquals(StudioGpuBlendModeCode.MULTIPLY, StudioGpuBlendShaderProgram.MODE_MULTIPLY)
        assertEquals(StudioGpuBlendModeCode.SCREEN, StudioGpuBlendShaderProgram.MODE_SCREEN)
        assertEquals(StudioGpuBlendModeCode.OVERLAY, StudioGpuBlendShaderProgram.MODE_OVERLAY)
        assertEquals(StudioGpuBlendModeCode.DARKEN, StudioGpuBlendShaderProgram.MODE_DARKEN)
        assertEquals(StudioGpuBlendModeCode.LIGHTEN, StudioGpuBlendShaderProgram.MODE_LIGHTEN)
    }

    @Test fun fragmentShaderDeclaresBothInputsAndControls() {
        val shader = StudioGpuBlendShaderProgram.FRAGMENT_SHADER
        listOf("uBackdrop", "uSource", "uOpacity", "uBlendMode").forEach {
            assertTrue("Missing shader interface $it", shader.contains(it))
        }
        assertTrue(shader.contains("texture2D(uBackdrop, vTexCoord)"))
        assertTrue(shader.contains("texture2D(uSource, vTexCoord)"))
    }

    @Test fun fragmentShaderImplementsEveryNonNormalBlendEquation() {
        val shader = StudioGpuBlendShaderProgram.FRAGMENT_SHADER
        listOf(
            "min(backdrop + source, 1.0)",
            "backdrop * source",
            "1.0 - (1.0 - backdrop) * (1.0 - source)",
            "2.0 * backdrop * source",
            "min(backdrop, source)",
            "max(backdrop, source)"
        ).forEach { equation -> assertTrue("Missing blend equation: $equation", shader.contains(equation)) }
    }

    @Test fun fragmentShaderUsesStraightAlphaSourceOverComposition() {
        val shader = StudioGpuBlendShaderProgram.FRAGMENT_SHADER
        assertTrue(shader.contains("source.a * clamp(uOpacity, 0.0, 1.0)"))
        assertTrue(shader.contains("sourceAlpha + backdropAlpha * (1.0 - sourceAlpha)"))
        assertTrue(shader.contains("(1.0 - sourceAlpha) * backdropAlpha * backdrop.rgb"))
        assertTrue(shader.contains("(1.0 - backdropAlpha) * sourceAlpha * source.rgb"))
        assertTrue(shader.contains("sourceAlpha * backdropAlpha * blended"))
        assertTrue(shader.contains("premultiplied / outputAlpha"))
    }

    @Test fun vertexShaderAppliesPerLayerTransformationMatrix() {
        val vertex = StudioGpuBlendShaderProgram.VERTEX_SHADER
        assertTrue(vertex.contains("uniform mat4 uTransformationMatrix"))
        assertTrue(vertex.contains("uTransformationMatrix * aPosition"))
    }

    @Test fun shaderDeclaresEs2CompatiblePrecisionAndTextureSampling() {
        val fragment = StudioGpuBlendShaderProgram.FRAGMENT_SHADER
        val vertex = StudioGpuBlendShaderProgram.VERTEX_SHADER
        assertTrue(fragment.contains("precision mediump float"))
        assertTrue(fragment.contains("texture2D"))
        assertTrue(vertex.contains("attribute vec4 aPosition"))
        assertTrue(vertex.contains("varying vec2 vTexCoord"))
    }
}
