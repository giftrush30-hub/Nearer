package com.nearer.app

import androidx.media3.common.ColorInfo
import androidx.media3.common.GlTextureInfo
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlTextureProducer
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@UnstableApi
@RunWith(RobolectricTestRunner::class)
class StudioGpuMedia3FrameSelectionSessionTest {
    private class RecordingProducer : GlTextureProducer {
        val released = mutableListOf<Long>()
        override fun releaseOutputTexture(presentationTimeUs: Long) {
            released += presentationTimeUs
        }
    }

    private class RecordingLeases : StudioGpuMedia3SessionLeaseStore {
        val values = linkedMapOf<Long, StudioGpuMedia3InputLease>()
        override fun retain(token: Long, lease: StudioGpuMedia3InputLease) =
            values.putIfAbsent(token, lease) == null
        override fun releaseOnGlThread(token: Long): Boolean {
            val lease = values[token] ?: return false
            lease.releaseOnGlThread()
            values.remove(token)
            return true
        }
        override fun get(token: Long) = values[token]
        override fun contains(token: Long) = values.containsKey(token)
        override fun size() = values.size
    }

    private class RecordingFences : StudioGpuMedia3SelectionFenceTracker {
        val pending = linkedMapOf<Long, List<Long>>()
        val completed = ArrayDeque<Long>()
        val producerWaits = mutableListOf<Long>()
        override fun awaitProducerWrite(syncObject: Long) {
            producerWaits += syncObject
        }
        override fun submitBatch(batchId: Long, textureTokens: List<Long>) {
            check(pending.putIfAbsent(batchId, textureTokens) == null)
        }
        override fun pollCompletedBatchIds(): List<Long> = buildList {
            while (completed.isNotEmpty()) add(completed.removeFirst())
        }
        override fun finishBatch(batchId: Long) {
            pending.remove(batchId)
        }
        override fun finishAll(): List<Long> {
            val result = pending.keys.toMutableList()
            pending.clear()
            while (completed.isNotEmpty()) result += completed.removeFirst()
            return result
        }
        fun signal(batchId: Long) {
            check(pending.remove(batchId) != null)
            completed.addLast(batchId)
        }
    }

    private class RecordingPublisher : StudioGpuMedia3SelectionBatchPublisher {
        var capacity = true
        var backPressure = false
        val batches = mutableListOf<StudioGpuMedia3FrameSelectionBatch>()
        val layerConfigs = mutableListOf<List<StudioGpuMedia3BlendLayerConfig>>()
        override fun hasOutputCapacity() = capacity
        override fun renderAndPublish(
            batch: StudioGpuMedia3FrameSelectionBatch,
            layerConfigs: List<StudioGpuMedia3BlendLayerConfig>,
            leasesByToken: Map<Long, StudioGpuMedia3InputLease>
        ): StudioGpuMedia3SelectionPublishResult {
            assertEquals(batch.framesByInput.values.map { it.textureToken }.toSet(), leasesByToken.keys)
            if (backPressure) return StudioGpuMedia3SelectionPublishResult.OUTPUT_BACK_PRESSURE
            batches += batch
            this.layerConfigs += layerConfigs
            return StudioGpuMedia3SelectionPublishResult.PUBLISHED
        }
    }

    private data class Fixture(
        val session: StudioGpuMedia3FrameSelectionSession,
        val leases: RecordingLeases,
        val fences: RecordingFences,
        val publisher: RecordingPublisher,
        val producers: MutableMap<Long, RecordingProducer>
    )

    private fun fixture(): Fixture {
        val leases = RecordingLeases()
        val fences = RecordingFences()
        val publisher = RecordingPublisher()
        val producers = linkedMapOf<Long, RecordingProducer>()
        val session = StudioGpuMedia3FrameSelectionSession(
            inputIds = listOf(0, 1),
            leases = leases,
            fences = fences,
            publisher = publisher,
            layerConfigsAt = { listOf(
                StudioGpuMedia3BlendLayerConfig(0, 0),
                StudioGpuMedia3BlendLayerConfig(1, 1)
            ) }
        )
        return Fixture(session, leases, fences, publisher, producers)
    }

    private fun offer(f: Fixture, inputId: Int, timeUs: Long, textureId: Int): StudioGpuMedia3SelectionOfferResult {
        val producer = RecordingProducer()
        val result = f.session.offerInputTexture(
            inputId, producer, GlTextureInfo(textureId, textureId + 100, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, timeUs
        )
        // Each lease token is allocated monotonically from one.
        if (result == StudioGpuMedia3SelectionOfferResult.ACCEPTED) {
            f.producers[f.leases.values.keys.maxOrNull()!!] = producer
        }
        return result
    }

    @Test fun selectsNearestSecondaryAndEarlierFrameWinsTie() {
        val f = fixture()
        offer(f, 0, 100L, 11)
        offer(f, 1, 90L, 12)
        offer(f, 1, 110L, 13)

        assertEquals(1, f.publisher.batches.size)
        val batch = f.publisher.batches.single()
        assertEquals(100L, batch.presentationTimeUs)
        assertEquals(90L, batch.framesByInput.getValue(1).presentationTimeUs)
        assertEquals(listOf(1L), f.fences.pending.keys.toList())
        f.session.close()
        assertEquals(0, f.leases.size())
    }

    @Test fun reusedSecondaryLeaseIsNotReleasedUntilEveryGpuBatchFenceCompletes() {
        val f = fixture()
        offer(f, 0, 100L, 21)
        offer(f, 0, 150L, 22)
        offer(f, 1, 110L, 23)
        offer(f, 1, 300L, 24)

        assertEquals(2, f.publisher.batches.size)
        assertEquals(110L, f.publisher.batches[0].framesByInput.getValue(1).presentationTimeUs)
        assertEquals(110L, f.publisher.batches[1].framesByInput.getValue(1).presentationTimeUs)
        val sharedSecondaryToken = f.publisher.batches[0].framesByInput.getValue(1).textureToken
        assertEquals(sharedSecondaryToken, f.publisher.batches[1].framesByInput.getValue(1).textureToken)

        f.session.signalEndOfInput(0)
        assertFalse(f.producers.getValue(sharedSecondaryToken).released.contains(110L))

        f.fences.signal(1L)
        f.session.drain()
        assertFalse("One remaining GPU read must keep the shared texture leased.",
            f.producers.getValue(sharedSecondaryToken).released.contains(110L))

        f.fences.signal(2L)
        f.session.drain()
        assertEquals(listOf(110L), f.producers.getValue(sharedSecondaryToken).released)
        f.session.close()
        assertEquals(0, f.leases.size())
    }

    @Test fun outputBackPressureRetainsSelectedBatchForRetry() {
        val f = fixture()
        f.publisher.backPressure = true
        offer(f, 0, 1_000L, 31)
        offer(f, 1, 900L, 32)
        offer(f, 1, 1_100L, 33)

        assertTrue(f.publisher.batches.isEmpty())
        // The selected pair and the future secondary lookahead frame all remain leased.
        assertEquals(3, f.leases.size())

        f.publisher.backPressure = false
        val result = f.session.drain()
        assertEquals(1, result.publishedBatches)
        assertEquals(1, f.publisher.batches.size)
        f.session.close()
        assertEquals(0, f.leases.size())
    }

    @Test fun outputCapacityStopsSelectionWithoutConsumingInputFrames() {
        val f = fixture()
        f.publisher.capacity = false
        offer(f, 0, 2_000L, 41)
        offer(f, 1, 1_900L, 42)
        offer(f, 1, 2_100L, 43)
        assertTrue(f.publisher.batches.isEmpty())
        assertEquals(3, f.leases.size())

        f.publisher.capacity = true
        assertEquals(1, f.session.drain().publishedBatches)
        f.session.close()
        assertEquals(0, f.leases.size())
    }

    @Test fun flushFinishesGpuBatchesAndReleasesAllQueuedAndInFlightLeases() {
        val f = fixture()
        offer(f, 0, 3_000L, 51)
        offer(f, 1, 2_900L, 52)
        offer(f, 1, 3_100L, 53)
        assertEquals(3, f.leases.size())
        assertEquals(3, f.session.flush())
        assertEquals(0, f.leases.size())
        assertTrue(f.fences.pending.isEmpty())
        assertEquals(3, f.producers.values.sumOf { it.released.size })
        f.session.close()
    }

    @Test fun producerFenceIsWaitedBeforePublishingAndReleasedOnce() {
        val f = fixture()
        val producer = RecordingProducer()
        val deletedFences = mutableListOf<Long>()
        val leases = RecordingLeases()
        val fences = RecordingFences()
        val session = StudioGpuMedia3FrameSelectionSession(
            inputIds = listOf(0, 1),
            leases = leases,
            fences = fences,
            publisher = RecordingPublisher(),
            layerConfigsAt = { emptyList() },
            deleteProducerFence = { deletedFences += it }
        )
        val result = session.offerInputTexture(
            0, producer, GlTextureInfo(61, 161, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 4_000L, producerSyncObject = 777L
        )
        assertEquals(StudioGpuMedia3SelectionOfferResult.ACCEPTED, result)
        session.offerInputTexture(
            1, RecordingProducer(), GlTextureInfo(62, 162, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 3_900L
        )
        session.offerInputTexture(
            1, RecordingProducer(), GlTextureInfo(63, 163, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 4_100L
        )
        assertEquals(listOf(777L), fences.producerWaits)
        session.close()
        assertTrue("The consumed producer fence must not be deleted a second time.", deletedFences.isEmpty())
        assertEquals(listOf(4_000L), producer.released)
    }
}
