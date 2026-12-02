package com.nearer.app

import androidx.media3.common.ColorInfo
import androidx.media3.common.GlTextureInfo
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlTextureProducer
import org.junit.Assert.*
import org.junit.Test

@UnstableApi
class StudioGpuMedia3InputLeaseTest {
    private class RecordingProducer : GlTextureProducer {
        val releasedTimestamps = mutableListOf<Long>()
        var failNextRelease = false
        override fun releaseOutputTexture(presentationTimeUs: Long) {
            if (failNextRelease) {
                failNextRelease = false
                error("simulated producer release failure")
            }
            releasedTimestamps += presentationTimeUs
        }
    }

    private fun lease(
        producer: RecordingProducer,
        timestamp: Long = 42L,
        producerSyncObject: Long? = null,
        deletedFences: MutableList<Long> = mutableListOf()
    ) = StudioGpuMedia3InputLease(
        inputId = 2,
        producer = producer,
        textureInfo = GlTextureInfo(17, 3, -1, 1280, 720),
        colorInfo = ColorInfo.SDR_BT709_LIMITED,
        presentationTimeUs = timestamp,
        producerSyncObject = producerSyncObject,
        deleteProducerFence = { deletedFences.add(it); Unit }
    )

    @Test fun retainsTextureAndColorMetadataWithoutTakingTextureOwnership() {
        val producer = RecordingProducer()
        val input = lease(producer)
        assertEquals(17, input.textureId)
        assertEquals(1280, input.width)
        assertEquals(720, input.height)
        assertEquals(ColorInfo.SDR_BT709_LIMITED, input.colorInfo)
        assertFalse(input.isReleased)
        assertTrue(producer.releasedTimestamps.isEmpty())
    }

    @Test fun releasesProducerOutputExactlyOnce() {
        val producer = RecordingProducer()
        val input = lease(producer, 1234L)
        assertTrue(input.releaseOnGlThread())
        assertFalse(input.releaseOnGlThread())
        assertTrue(input.isReleased)
        assertEquals(listOf(1234L), producer.releasedTimestamps)
    }

    @Test fun releaseDeletesUnconsumedProducerFenceBeforeReturningTextureSlot() {
        val producer = RecordingProducer()
        val deletedFences = mutableListOf<Long>()
        val input = lease(producer, 88L, producerSyncObject = 901L, deletedFences = deletedFences)
        assertTrue(input.releaseOnGlThread())
        assertEquals(listOf(901L), deletedFences)
        assertEquals(listOf(88L), producer.releasedTimestamps)
        assertNull(input.takeProducerSyncObject())
        assertFalse(input.releaseOnGlThread())
    }

    @Test fun transferredProducerFenceIsNotDeletedTwiceByLeaseRelease() {
        val producer = RecordingProducer()
        val deletedFences = mutableListOf<Long>()
        val input = lease(producer, 89L, producerSyncObject = 902L, deletedFences = deletedFences)
        assertEquals(902L, input.takeProducerSyncObject())
        assertTrue(input.releaseOnGlThread())
        assertTrue(deletedFences.isEmpty())
        assertEquals(listOf(89L), producer.releasedTimestamps)
    }

    @Test fun failedProducerReleaseKeepsUnconsumedFenceRetryable() {
        val producer = RecordingProducer()
        val deletedFences = mutableListOf<Long>()
        val input = lease(producer, 77L, producerSyncObject = 903L, deletedFences = deletedFences)
        val registry = StudioGpuMedia3LeaseRegistry()
        assertTrue(registry.retain(9L, input))
        producer.failNextRelease = true
        assertThrows(IllegalStateException::class.java) {
            registry.releaseOnGlThread(9L)
        }
        assertEquals(1, registry.size())
        assertFalse(input.isReleased)
        // The sync object was deleted before Media3 rejected the texture-slot release.
        assertEquals(listOf(903L), deletedFences)
        assertTrue(registry.releaseOnGlThread(9L))
        assertEquals(listOf(903L), deletedFences)
        assertEquals(0, registry.size())
        assertEquals(listOf(77L), producer.releasedTimestamps)
    }

    @Test fun registryRetainsAndReleasesByUniqueToken() {
        val producer = RecordingProducer()
        val input = lease(producer, 99L)
        val registry = StudioGpuMedia3LeaseRegistry()
        assertTrue(registry.retain(7L, input))
        assertFalse(registry.retain(7L, input))
        assertEquals(1, registry.size())
        assertTrue(registry.releaseOnGlThread(7L))
        assertFalse(registry.releaseOnGlThread(7L))
        assertEquals(0, registry.size())
        assertEquals(listOf(99L), producer.releasedTimestamps)
    }

    @Test fun releaseAllDrainsEveryRetainedLeaseExactlyOnce() {
        val firstProducer = RecordingProducer()
        val secondProducer = RecordingProducer()
        val registry = StudioGpuMedia3LeaseRegistry()
        assertTrue(registry.retain(1L, lease(firstProducer, 10L)))
        assertTrue(registry.retain(2L, lease(secondProducer, 20L)))
        assertEquals(2, registry.releaseAllOnGlThread())
        assertEquals(0, registry.releaseAllOnGlThread())
        assertEquals(0, registry.size())
        assertEquals(listOf(10L), firstProducer.releasedTimestamps)
        assertEquals(listOf(20L), secondProducer.releasedTimestamps)
    }

    @Test fun invalidTextureMetadataIsRejectedBeforeRetention() {
        val producer = RecordingProducer()
        assertThrows(IllegalArgumentException::class.java) {
            StudioGpuMedia3InputLease(
                0, producer, GlTextureInfo(0, -1, -1, 1, 1),
                ColorInfo.SDR_BT709_LIMITED, 0L
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            StudioGpuMedia3InputLease(
                0, producer, GlTextureInfo(1, -1, -1, 0, 1),
                ColorInfo.SDR_BT709_LIMITED, 0L
            )
        }
    }
}
