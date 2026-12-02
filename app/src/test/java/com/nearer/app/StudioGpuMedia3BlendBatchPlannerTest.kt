package com.nearer.app

import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.GlTextureInfo
import androidx.media3.effect.GlTextureProducer
import androidx.media3.effect.StaticOverlaySettings
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@UnstableApi
@RunWith(RobolectricTestRunner::class)
class StudioGpuMedia3BlendBatchPlannerTest {
    private class Producer : GlTextureProducer {
        override fun releaseOutputTexture(presentationTimeUs: Long) = Unit
    }

    private fun lease(
        inputId: Int,
        textureId: Int,
        timeUs: Long,
        fence: Long? = 100L,
        colorInfo: ColorInfo = ColorInfo.SDR_BT709_LIMITED
    ) =
        StudioGpuMedia3InputLease(
            inputId = inputId,
            producer = Producer(),
            textureInfo = GlTextureInfo(textureId, 3, -1, 640, 480),
            colorInfo = colorInfo,
            presentationTimeUs = timeUs,
            producerSyncObject = fence
        )

    private fun batch() = StudioGpuFrameBatch(
        presentationTimeUs = 1_000_000L,
        framesByInput = linkedMapOf(
            0 to StudioGpuQueuedFrame(0, 1_000_000L, 11L),
            1 to StudioGpuQueuedFrame(1, 1_000_700L, 12L)
        )
    )

    private fun configs() = listOf(
        StudioGpuMedia3BlendLayerConfig(0, zIndex = 5, opacity = 1f),
        StudioGpuMedia3BlendLayerConfig(1, zIndex = 1, opacity = 0.6f, blendModeCode = StudioGpuBlendShaderProgram.MODE_SCREEN)
    )

    private fun leases() = mapOf(
        11L to lease(0, 21, 1_000_000L),
        12L to lease(1, 22, 1_000_700L)
    )

    @Test fun acceptsSingleInputCompositionAsAValidGpuBatch() {
        val singleBatch = StudioGpuFrameBatch(
            presentationTimeUs = 500_000L,
            framesByInput = mapOf(7 to StudioGpuQueuedFrame(7, 500_000L, 77L))
        )
        val singleLease = mapOf(77L to lease(7, 27, 500_000L, fence = null))
        val singleConfig = listOf(StudioGpuMedia3BlendLayerConfig(7, zIndex = 0))
        val plan = StudioGpuMedia3BlendBatchPlanner.plan(singleBatch, singleConfig, singleLease)
        assertTrue(plan.errors.joinToString(), plan.isValid)
        assertEquals(listOf(27), plan.renderLayers.map { it.textureId })
    }

    @Test fun createsBackToFrontRenderPlanByZOrder() {
        val plan = StudioGpuMedia3BlendBatchPlanner.plan(batch(), configs(), leases())
        assertTrue(plan.errors.joinToString(), plan.isValid)
        assertEquals(listOf(1, 0), plan.layers.map { it.inputId })
        assertEquals(listOf(22, 21), plan.renderLayers.map { it.textureId })
        assertEquals(listOf(12L, 11L), plan.textureTokens)
        assertEquals(1_000_000L, plan.presentationTimeUs)
    }

    @Test fun rejectsFrameMapIdentityAndInvalidLeaseTokens() {
        val mismatchedIdentity = batch().copy(
            framesByInput = mapOf(
                0 to StudioGpuQueuedFrame(1, 1_000_000L, 11L),
                1 to StudioGpuQueuedFrame(1, 1_000_700L, 12L)
            )
        )
        assertFalse(
            StudioGpuMedia3BlendBatchPlanner.plan(mismatchedIdentity, configs(), leases()).isValid
        )
        val invalidToken = batch().copy(
            framesByInput = mapOf(
                0 to StudioGpuQueuedFrame(0, 1_000_000L, 0L),
                1 to StudioGpuQueuedFrame(1, 1_000_700L, 12L)
            )
        )
        assertFalse(
            StudioGpuMedia3BlendBatchPlanner.plan(invalidToken, configs(), leases()).isValid
        )
    }

    @Test fun rejectsMissingOrExtraLayerConfiguration() {
        val missing = StudioGpuMedia3BlendBatchPlanner.plan(batch(), configs().take(1), leases())
        assertFalse(missing.isValid)
        val extra = StudioGpuMedia3BlendBatchPlanner.plan(
            batch(), configs() + StudioGpuMedia3BlendLayerConfig(2, 3), leases()
        )
        assertFalse(extra.isValid)
    }

    @Test fun rejectsMissingLeaseAndMismatchedInputIdentity() {
        assertFalse(
            StudioGpuMedia3BlendBatchPlanner.plan(batch(), configs(), emptyMap()).isValid
        )
        val wrongIdentity = mapOf(
            11L to lease(1, 21, 1_000_000L),
            12L to lease(1, 22, 1_000_700L)
        )
        assertFalse(
            StudioGpuMedia3BlendBatchPlanner.plan(batch(), configs(), wrongIdentity).isValid
        )
    }

    @Test fun rejectsInvalidOpacityAndBlendMode() {
        val bad = listOf(
            StudioGpuMedia3BlendLayerConfig(0, 0, Float.NaN),
            StudioGpuMedia3BlendLayerConfig(1, 1, 1f, 99)
        )
        assertFalse(StudioGpuMedia3BlendBatchPlanner.plan(batch(), bad, leases()).isValid)
    }

    @Test fun rejectsMixedColorInfoAndHdrInputs() {
        val mixed = mapOf(
            11L to lease(0, 21, 1_000_000L),
            12L to lease(1, 22, 1_000_700L, colorInfo = ColorInfo.SRGB_BT709_FULL)
        )
        assertFalse(StudioGpuMedia3BlendBatchPlanner.plan(batch(), configs(), mixed).isValid)

        val hdr = ColorInfo.Builder().setColorTransfer(C.COLOR_TRANSFER_ST2084).build()
        val hdrLeases = mapOf(
            11L to lease(0, 21, 1_000_000L, colorInfo = hdr),
            12L to lease(1, 22, 1_000_700L, colorInfo = hdr)
        )
        assertFalse(StudioGpuMedia3BlendBatchPlanner.plan(batch(), configs(), hdrLeases).isValid)

        val tenBit = ColorInfo.Builder()
            .setColorTransfer(C.COLOR_TRANSFER_SDR)
            .setLumaBitdepth(10)
            .setChromaBitdepth(10)
            .build()
        val highBitDepthLeases = mapOf(
            11L to lease(0, 21, 1_000_000L, colorInfo = tenBit),
            12L to lease(1, 22, 1_000_700L, colorInfo = tenBit)
        )
        assertFalse(
            StudioGpuMedia3BlendBatchPlanner.plan(batch(), configs(), highBitDepthLeases).isValid
        )
    }

    @Test fun acceptsMedia3AlphaScaleAboveOne() {
        val configs = listOf(
            StudioGpuMedia3BlendLayerConfig(0, 0, opacity = 1.5f),
            StudioGpuMedia3BlendLayerConfig(1, 1)
        )
        val plan = StudioGpuMedia3BlendBatchPlanner.plan(batch(), configs, leases())
        assertTrue(plan.errors.joinToString(), plan.isValid)
    }

    @Test fun acceptsMedia3QueueInputWithoutExplicitFenceHandle() {
        // VideoCompositor.queueInputTexture does not carry a syncObject. In that contract,
        // producer and compositor work must be serialized through the shared GL context.
        val noFence = mapOf(
            11L to lease(0, 21, 1_000_000L, fence = null),
            12L to lease(1, 22, 1_000_700L, fence = null)
        )
        val plan = StudioGpuMedia3BlendBatchPlanner.plan(batch(), configs(), noFence)
        assertTrue(plan.errors.joinToString(), plan.isValid)
        assertTrue(plan.layers.all { it.producerSyncObject == null })
    }

    @Test fun rejectsLeaseTimestampMismatchAndOutOfToleranceFrames() {
        val mismatch = mapOf(
            11L to lease(0, 21, 999_000L),
            12L to lease(1, 22, 1_000_700L)
        )
        assertFalse(
            StudioGpuMedia3BlendBatchPlanner.plan(batch(), configs(), mismatch).isValid
        )
        val lateBatch = batch().copy(
            framesByInput = batch().framesByInput + (
                1 to StudioGpuQueuedFrame(1, 1_002_000L, 12L)
            )
        )
        assertFalse(
            StudioGpuMedia3BlendBatchPlanner.plan(lateBatch, configs(), leases()).isValid
        )
    }

    @Test fun mapsMedia3OverlaySettingsIntoGpuLayerConfig() {
        val overlay = StaticOverlaySettings.Builder()
            .setAlphaScale(1.4f)
            .setBackgroundFrameAnchor(0.2f, -0.3f)
            .setOverlayFrameAnchor(-0.5f, 0.25f)
            .setScale(-0.6f, 0.7f)
            .setRotationDegrees(30f)
            .build()
        val config = StudioGpuMedia3BlendLayerConfig.fromOverlaySettings(
            inputId = 1,
            zIndex = 4,
            overlaySettings = overlay,
            blendModeCode = StudioGpuBlendShaderProgram.MODE_SCREEN
        )
        assertEquals(1.4f, config.opacity, 0f)
        assertEquals(StudioGpuBlendShaderProgram.MODE_SCREEN, config.blendModeCode)
        assertEquals(0.2f, config.transform.backgroundAnchorX, 0f)
        assertEquals(-0.3f, config.transform.backgroundAnchorY, 0f)
        assertEquals(-0.5f, config.transform.overlayAnchorX, 0f)
        assertEquals(0.25f, config.transform.overlayAnchorY, 0f)
        assertEquals(-0.6f, config.transform.scaleX, 0f)
        assertEquals(0.7f, config.transform.scaleY, 0f)
        assertEquals(30f, config.transform.rotationDegrees, 0f)
    }

    @Test fun carriesMedia3OverlayPositionScaleAndRotationIntoRenderPass() {
        val transformedConfigs = listOf(
            StudioGpuMedia3BlendLayerConfig(
                0, zIndex = 0,
                transform = StudioGpuOverlayTransform(backgroundAnchorX = 0.35f, scaleX = 0.6f, scaleY = 0.7f, rotationDegrees = 18f)
            ),
            StudioGpuMedia3BlendLayerConfig(1, zIndex = 1)
        )
        val plan = StudioGpuMedia3BlendBatchPlanner.plan(batch(), transformedConfigs, leases())
        assertTrue(plan.errors.joinToString(), plan.isValid)
        assertTrue(plan.layers.first { it.inputId == 0 }.transformationMatrix.any { kotlin.math.abs(it) > 0.0001f })
        assertEquals(
            plan.layers.first { it.inputId == 0 }.transformationMatrix.toList(),
            plan.renderLayers.first { it.textureId == 21 }.transformationMatrix.toList()
        )
    }

    @Test fun rejectsInvalidOverlayTransformBeforeGpuExecution() {
        val badConfigs = listOf(
            StudioGpuMedia3BlendLayerConfig(0, 0, transform = StudioGpuOverlayTransform(scaleX = 0f)),
            StudioGpuMedia3BlendLayerConfig(1, 1)
        )
        assertFalse(StudioGpuMedia3BlendBatchPlanner.plan(batch(), badConfigs, leases()).isValid)
    }

    @Test fun rejectsAliasedTextureIdsAndLeaseTokens() {
        val aliasedTextures = mapOf(
            11L to lease(0, 21, 1_000_000L),
            12L to lease(1, 21, 1_000_700L)
        )
        assertFalse(
            StudioGpuMedia3BlendBatchPlanner.plan(batch(), configs(), aliasedTextures).isValid
        )
        val duplicateTokens = batch().copy(
            framesByInput = mapOf(
                0 to StudioGpuQueuedFrame(0, 1_000_000L, 11L),
                1 to StudioGpuQueuedFrame(1, 1_000_700L, 11L)
            )
        )
        assertFalse(
            StudioGpuMedia3BlendBatchPlanner.plan(duplicateTokens, configs(), leases()).isValid
        )
    }
    @Test fun nearestSecondaryPolicyAllowsTimestampSkewButKeepsPrimaryCadence() {
        val selected = StudioGpuFrameBatch(
            presentationTimeUs = 2_000_000L,
            framesByInput = linkedMapOf(
                0 to StudioGpuQueuedFrame(0, 2_000_000L, 11L),
                1 to StudioGpuQueuedFrame(1, 2_033_333L, 12L)
            )
        )
        val selectedLeases = mapOf(
            11L to lease(0, 21, 2_000_000L),
            12L to lease(1, 22, 2_033_333L)
        )
        val strict = StudioGpuMedia3BlendBatchPlanner.plan(selected, configs(), selectedLeases)
        assertFalse(strict.isValid)

        val nearest = StudioGpuMedia3BlendBatchPlanner.plan(
            selected, configs(), selectedLeases,
            timestampPolicy = StudioGpuMedia3BatchTimestampPolicy.PRIMARY_CADENCE_NEAREST_SECONDARY,
            primaryInputId = 0
        )
        assertTrue(nearest.errors.joinToString(), nearest.isValid)
        assertEquals(2_000_000L, nearest.presentationTimeUs)
        assertEquals(2_033_333L, nearest.layers.first { it.inputId == 1 }.let {
            selectedLeases.getValue(it.textureToken).presentationTimeUs
        })
    }

    @Test fun nearestSecondaryPolicyRequiresPrimaryFrameAtOutputTimestamp() {
        val wrongPrimary = batch().copy(
            framesByInput = batch().framesByInput + (
                0 to StudioGpuQueuedFrame(0, 999_000L, 11L)
            )
        )
        val plan = StudioGpuMedia3BlendBatchPlanner.plan(
            wrongPrimary, configs(), leases(),
            timestampPolicy = StudioGpuMedia3BatchTimestampPolicy.PRIMARY_CADENCE_NEAREST_SECONDARY,
            primaryInputId = 0
        )
        assertFalse(plan.isValid)
        assertTrue(plan.errors.any { it.contains("Primary input timestamp") })
    }

    @Test fun nearestSecondaryPolicyRequiresExplicitRegisteredPrimary() {
        val plan = StudioGpuMedia3BlendBatchPlanner.plan(
            batch(), configs(), leases(),
            timestampPolicy = StudioGpuMedia3BatchTimestampPolicy.PRIMARY_CADENCE_NEAREST_SECONDARY
        )
        assertFalse(plan.isValid)
        assertTrue(plan.errors.any { it.contains("primary input") })
    }

    @Test fun strictTimestampDeltaCannotOverflowAtExtremeNonNegativeValues() {
        val extreme = StudioGpuFrameBatch(
            presentationTimeUs = Long.MAX_VALUE,
            framesByInput = mapOf(
                0 to StudioGpuQueuedFrame(0, Long.MAX_VALUE, 11L),
                1 to StudioGpuQueuedFrame(1, 0L, 12L)
            )
        )
        val extremeLeases = mapOf(
            11L to lease(0, 21, Long.MAX_VALUE),
            12L to lease(1, 22, 0L)
        )
        val plan = StudioGpuMedia3BlendBatchPlanner.plan(extreme, configs(), extremeLeases)
        assertFalse(plan.isValid)
        assertTrue(plan.errors.any { it.contains("timestamp tolerance") })
    }

}
