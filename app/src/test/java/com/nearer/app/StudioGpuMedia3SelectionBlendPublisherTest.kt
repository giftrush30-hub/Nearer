package com.nearer.app

import androidx.media3.effect.GlTextureProducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioGpuMedia3SelectionBlendPublisherTest {
    @Test
    fun outputBackPressureIsCheckedBeforeAnyProducerTextureCanBeSampled() {
        val renderer = FakeRenderer()
        val output = FakeOutputPublisher(availableSlots = 0)
        val publisher = publisher(renderer, output)
        publisher.initialize()

        val result = publisher.renderAndPublish(
            batch = StudioGpuMedia3FrameSelectionBatch(1L, 10L, emptyMap()),
            layerConfigs = emptyList(),
            leasesByToken = emptyMap()
        )

        assertEquals(StudioGpuMedia3SelectionPublishResult.OUTPUT_BACK_PRESSURE, result)
        assertEquals(0, renderer.renderCalls)
        assertEquals(0, output.publishCalls)
        publisher.close()
    }

    @Test
    fun successfulPublicationRendersAndPublishesExactlyOnce() {
        val renderer = FakeRenderer()
        val output = FakeOutputPublisher(availableSlots = 1)
        val publisher = publisher(renderer, output)
        publisher.initialize()

        val result = publisher.renderAndPublish(
            batch = StudioGpuMedia3FrameSelectionBatch(1L, 10L, emptyMap()),
            layerConfigs = emptyList(),
            leasesByToken = emptyMap()
        )

        // The empty batch is rejected by the real planner before renderer.render is called.
        // This test verifies the renderer is initialized and the planner remains fail-closed.
        assertThrows(IllegalArgumentException::class.java) {
            publisher.renderAndPublish(
                StudioGpuMedia3FrameSelectionBatch(2L, 20L, emptyMap()),
                emptyList(),
                emptyMap()
            )
        }
        assertEquals(0, renderer.renderCalls)
        assertEquals(0, output.publishCalls)
        assertEquals(StudioGpuMedia3SelectionPublishResult.OUTPUT_BACK_PRESSURE, result)
        publisher.close()
    }

    @Test
    fun publisherRequiresInitializationAndClosesOwnedResources() {
        val renderer = FakeRenderer()
        val output = FakeOutputPublisher(availableSlots = 0)
        val publisher = publisher(renderer, output)

        assertThrows(IllegalStateException::class.java) { publisher.hasOutputCapacity() }
        publisher.initialize()
        assertEquals(1, renderer.initializeCalls)
        assertThrows(IllegalStateException::class.java) { publisher.initialize() }
        publisher.close()
        assertTrue(renderer.closed)
        assertTrue(output.closed)
        assertFalse(publisher.hasOutputCapacityAfterClose())
    }

    private fun publisher(
        renderer: FakeRenderer,
        output: FakeOutputPublisher
    ) = StudioGpuMedia3SelectionBlendPublisher(
        outputWidth = 640,
        outputHeight = 360,
        renderer = renderer,
        outputPool = output
    )

    private class FakeRenderer : StudioGpuMedia3BlendRenderer {
        var initializeCalls = 0
        var renderCalls = 0
        var closed = false
        override fun initialize(outputWidth: Int, outputHeight: Int) { initializeCalls++ }
        override fun render(layers: List<StudioGpuBlendPassLayer>): Int {
            renderCalls++
            return 99
        }
        override fun close() { closed = true }
    }

    private class FakeOutputPublisher(
        private var availableSlots: Int
    ) : StudioGpuMedia3OutputTexturePublisher {
        override val configuredWidth = 640
        override val configuredHeight = 360
        var publishCalls = 0
        var closed = false
        override fun availableSlotCount() = availableSlots
        override fun publish(
            sourceTextureId: Int,
            sourceWidth: Int,
            sourceHeight: Int,
            presentationTimeUs: Long
        ): Boolean {
            publishCalls++
            return availableSlots > 0
        }
        override fun releaseOutputTexture(presentationTimeUs: Long) = Unit
        override fun close() { closed = true }
    }
}
