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
class StudioGpuMedia3CompositorSessionTest {
    private class RecordingProducer : GlTextureProducer {
        val released = mutableListOf<Long>()
        override fun releaseOutputTexture(presentationTimeUs: Long) {
            released += presentationTimeUs
        }
    }

    private class RecordingLeases : StudioGpuMedia3SessionLeaseStore {
        val values = linkedMapOf<Long, StudioGpuMedia3InputLease>()
        override fun retain(token: Long, lease: StudioGpuMedia3InputLease) = values.putIfAbsent(token, lease) == null
        override fun releaseOnGlThread(token: Long): Boolean {
            val lease = values[token] ?: return false
            lease.releaseOnGlThread()
            values.remove(token)
            return true
        }
        override fun get(token: Long) = values[token]
        override fun contains(token: Long) = values.containsKey(token)
        override fun size() = values.size
        fun releaseAll(): Int {
            val tokens = values.keys.toList()
            tokens.forEach(::releaseOnGlThread)
            return tokens.size
        }
    }

    private class RecordingFences(private val leases: RecordingLeases) : StudioGpuMedia3SessionFenceController {
        var polls = 0
        var teardownCalls = 0
        override fun pollCompletedReads(): Int { polls++; return 0 }
        override fun finishAndReleaseTokens(textureTokens: List<Long>) =
            textureTokens.count(leases::releaseOnGlThread)
        override fun finishAndReleaseAll(): Int { teardownCalls++; return leases.releaseAll() }
    }

    private class RecordingPublisher : StudioGpuMedia3BatchPublisher {
        var backPressure = false
        var failure: RuntimeException? = null
        val published = mutableListOf<StudioGpuFrameBatch>()
        val configs = mutableListOf<List<StudioGpuMedia3BlendLayerConfig>>()
        override fun renderAndPublish(
            batch: StudioGpuFrameBatch,
            layerConfigs: List<StudioGpuMedia3BlendLayerConfig>
        ): StudioGpuMedia3PublishResult {
            failure?.let { throw it }
            if (backPressure) return StudioGpuMedia3PublishResult.OUTPUT_BACK_PRESSURE
            published += batch
            configs += layerConfigs
            return StudioGpuMedia3PublishResult.PUBLISHED
        }
    }

    private fun leaseProducer() = RecordingProducer()

    private fun offer(
        session: StudioGpuMedia3CompositorSession,
        inputId: Int,
        timeUs: Long,
        textureId: Int
    ): Pair<StudioGpuMedia3OfferResult, RecordingProducer> {
        val producer = leaseProducer()
        val result = session.offerInputTexture(
            inputId = inputId,
            producer = producer,
            textureInfo = GlTextureInfo(textureId, textureId + 100, -1, 640, 480),
            colorInfo = ColorInfo.SDR_BT709_LIMITED,
            presentationTimeUs = timeUs
        )
        return result to producer
    }

    private data class Fixture(
        val session: StudioGpuMedia3CompositorSession,
        val leases: RecordingLeases,
        val fences: RecordingFences,
        val publisher: RecordingPublisher,
        val deletedProducerFences: MutableList<Long>
    )

    private fun fixture(): Fixture {
        val leases = RecordingLeases()
        val fences = RecordingFences(leases)
        val publisher = RecordingPublisher()
        val deletedProducerFences = mutableListOf<Long>()
        val session = StudioGpuMedia3CompositorSession(
            inputIds = listOf(0, 1),
            leases = leases,
            fences = fences,
            publisher = publisher,
            layerConfigsAt = { listOf(StudioGpuMedia3BlendLayerConfig(0, 0), StudioGpuMedia3BlendLayerConfig(1, 1)) },
            deleteProducerFence = { deletedProducerFences.add(it); Unit }
        )
        return Fixture(session, leases, fences, publisher, deletedProducerFences)
    }

    @Test fun singleInputCompositionPublishesWithoutWaitingForSecondaryInput() {
        val leases = RecordingLeases()
        val fences = RecordingFences(leases)
        val publisher = RecordingPublisher()
        val session = StudioGpuMedia3CompositorSession(
            inputIds = listOf(7),
            leases = leases,
            fences = fences,
            publisher = publisher,
            layerConfigsAt = { listOf(StudioGpuMedia3BlendLayerConfig(7, 0)) }
        )
        val result = session.offerInputTexture(
            7, RecordingProducer(), GlTextureInfo(17, 117, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 3_000_000L
        )
        assertEquals(StudioGpuMedia3OfferResult.ACCEPTED, result)
        assertEquals(1, publisher.published.size)
        assertEquals(3_000_000L, publisher.published.single().presentationTimeUs)
        session.close()
        assertEquals(0, leases.size())
    }

    @Test fun matchingInputsPublishOneBatchAndRetainUntilFenceControllerReleases() {
        val f = fixture()
        assertEquals(StudioGpuMedia3OfferResult.ACCEPTED, offer(f.session, 0, 1_000_000L, 11).first)
        assertEquals(StudioGpuMedia3OfferResult.ACCEPTED, offer(f.session, 1, 1_000_500L, 12).first)
        assertEquals(1, f.publisher.published.size)
        assertEquals(1_000_000L, f.publisher.published.single().presentationTimeUs)
        assertEquals(2, f.leases.size())
        assertEquals(2, f.fences.polls)
        f.session.close()
        assertEquals(0, f.leases.size())
        assertEquals(1, f.fences.teardownCalls)
    }

    @Test fun outputBackPressureKeepsBatchForRetryWithoutDroppingLeases() {
        val f = fixture()
        f.publisher.backPressure = true
        offer(f.session, 0, 2_000_000L, 21)
        val result = f.session.offerInputTexture(
            1, RecordingProducer(), GlTextureInfo(22, 122, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 2_000_000L
        )
        assertEquals(StudioGpuMedia3OfferResult.ACCEPTED, result)
        assertTrue(f.publisher.published.isEmpty())
        assertEquals(2, f.leases.size())

        f.publisher.backPressure = false
        val drained = f.session.drain()
        assertEquals(1, drained.publishedBatches)
        assertFalse(drained.outputBackPressure)
        assertEquals(1, f.publisher.published.size)
        f.session.close()
        assertEquals(0, f.leases.size())
    }


    @Test fun failedBatchIsNotRetriedAndItsLeasesAreReleased() {
        val f = fixture()
        f.publisher.failure = IllegalStateException("synthetic renderer failure")
        offer(f.session, 0, 10_000_000L, 101)
        try {
            f.session.offerInputTexture(
                1, RecordingProducer(), GlTextureInfo(102, 202, -1, 640, 480),
                ColorInfo.SDR_BT709_LIMITED, 10_000_000L
            )
            fail("Expected publisher failure.")
        } catch (expected: IllegalStateException) {
            assertEquals("synthetic renderer failure", expected.message)
        }
        assertEquals(0, f.leases.size())
        f.publisher.failure = null
        val drained = f.session.drain()
        assertEquals(0, drained.publishedBatches)
        assertTrue(f.publisher.published.isEmpty())
        f.session.close()
    }

    @Test fun flushReleasesQueuedLeasesAndAllowsTheNextStreamToRender() {
        val f = fixture()
        val stale = offer(f.session, 0, 1_000_000L, 81)
        assertEquals(StudioGpuMedia3OfferResult.ACCEPTED, stale.first)
        assertEquals(1, f.leases.size())

        assertEquals(1, f.session.flush())
        assertEquals(0, f.leases.size())
        assertEquals(listOf(1_000_000L), stale.second.released)

        assertEquals(StudioGpuMedia3OfferResult.ACCEPTED, offer(f.session, 0, 2_000_000L, 82).first)
        assertEquals(StudioGpuMedia3OfferResult.ACCEPTED, offer(f.session, 1, 2_000_000L, 83).first)
        assertEquals(1, f.publisher.published.size)
        assertEquals(2_000_000L, f.publisher.published.single().presentationTimeUs)

        f.session.close()
        assertEquals(0, f.leases.size())
    }

    @Test fun zeroProducerFenceRejectsFrameAndReleasesProducerSlot() {
        val f = fixture()
        val producer = RecordingProducer()
        val result = f.session.offerInputTexture(
            0, producer, GlTextureInfo(30, 130, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 2_500_000L, producerSyncObject = 0L
        )
        assertEquals(StudioGpuMedia3OfferResult.INVALID_PRODUCER_FENCE, result)
        assertEquals(listOf(2_500_000L), producer.released)
        assertEquals(0, f.leases.size())
        assertTrue(f.deletedProducerFences.isEmpty())
        f.session.close()
    }

    @Test fun negativeProducerFenceRejectsFrameAndReleasesProducerSlot() {
        val f = fixture()
        val producer = RecordingProducer()
        val result = f.session.offerInputTexture(
            0, producer, GlTextureInfo(32, 132, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 2_600_000L, producerSyncObject = -1L
        )
        assertEquals(StudioGpuMedia3OfferResult.INVALID_PRODUCER_FENCE, result)
        assertEquals(listOf(2_600_000L), producer.released)
        assertEquals(0, f.leases.size())
        f.session.close()
    }

    @Test fun unknownInputIsReleasedImmediately() {
        val f = fixture()
        val producer = RecordingProducer()
        assertEquals(
            StudioGpuMedia3OfferResult.UNKNOWN_INPUT,
            f.session.offerInputTexture(
                9, producer, GlTextureInfo(31, 131, -1, 640, 480),
                ColorInfo.SDR_BT709_LIMITED, 3_000_000L, producerSyncObject = 777L
            )
        )
        assertEquals(listOf(3_000_000L), producer.released)
        assertEquals(listOf(777L), f.deletedProducerFences)
        assertEquals(0, f.leases.size())
        f.session.close()
    }

    @Test fun staleSecondaryFramesAreReleasedWhenPrimaryClockAdvances() {
        val f = fixture()
        val staleProducer = RecordingProducer()
        f.session.offerInputTexture(
            1, staleProducer, GlTextureInfo(41, 141, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 4_000_000L
        )
        offer(f.session, 0, 4_010_000L, 42)
        offer(f.session, 0, 4_020_000L, 43)
        val next = offer(f.session, 1, 4_020_500L, 44)
        assertEquals(StudioGpuMedia3OfferResult.ACCEPTED, next.first)
        assertEquals(listOf(4_000_000L), staleProducer.released)
        assertEquals(1, f.publisher.published.size)
        f.session.close()
    }

    @Test fun endOfInputReleasesUnmatchablePrimaryFrames() {
        val f = fixture()
        val primary = offer(f.session, 0, 5_000_000L, 51).second
        f.session.signalEndOfInput(1)
        assertEquals(listOf(5_000_000L), primary.released)
        assertEquals(0, f.publisher.published.size)
        f.session.close()
    }


    @Test fun inputEndedBeforeFirstFrameDoesNotBlockTheRemainingSession() {
        val f = fixture()
        f.session.signalEndOfInput(1)
        val primary = offer(f.session, 0, 5_500_000L, 55).second
        assertEquals(listOf(5_500_000L), primary.released)
        assertEquals(0, f.leases.size())
        assertEquals(0, f.publisher.published.size)
        f.session.close()
    }

    @Test fun nonMonotonicInputIsReleasedImmediately() {
        val f = fixture()
        offer(f.session, 0, 7_000_000L, 71)
        val producer = RecordingProducer()
        val result = f.session.offerInputTexture(
            0, producer, GlTextureInfo(72, 172, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 7_000_000L
        )
        assertEquals(StudioGpuMedia3OfferResult.NON_MONOTONIC_TIMESTAMP, result)
        assertEquals(listOf(7_000_000L), producer.released)
        assertEquals(1, f.leases.size())
        f.session.close()
    }

    @Test fun fullInputQueueReturnsBackPressureAndReleasesRejectedProducer() {
        val f = fixture()
        offer(f.session, 0, 8_000_000L, 81)
        offer(f.session, 0, 8_010_000L, 82)
        offer(f.session, 0, 8_020_000L, 83)
        val producer = RecordingProducer()
        val result = f.session.offerInputTexture(
            0, producer, GlTextureInfo(84, 184, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 8_030_000L
        )
        assertEquals(StudioGpuMedia3OfferResult.BACK_PRESSURE, result)
        assertEquals(listOf(8_030_000L), producer.released)
        assertEquals(3, f.leases.size())
        f.session.close()
    }

    @Test fun endedInputRejectsAndReleasesLaterTexture() {
        val f = fixture()
        f.session.signalEndOfInput(1)
        val producer = RecordingProducer()
        val result = f.session.offerInputTexture(
            1, producer, GlTextureInfo(91, 191, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 9_000_000L
        )
        assertEquals(StudioGpuMedia3OfferResult.INPUT_ENDED, result)
        assertEquals(listOf(9_000_000L), producer.released)
        assertEquals(0, f.leases.size())
        f.session.close()
    }

    @Test fun closeReleasesQueuedUnmatchedFramesAndTheirUnconsumedProducerFences() {
        val f = fixture()
        val queued = RecordingProducer()
        f.session.offerInputTexture(
            0, queued, GlTextureInfo(61, 161, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 6_000_000L, producerSyncObject = 888L
        )
        f.session.close()
        assertEquals(listOf(6_000_000L), queued.released)
        assertEquals(listOf(888L), f.deletedProducerFences)
        assertEquals(0, f.leases.size())
    }
    @Test fun flushDirectlyReleasesQueuedLeasesNotTrackedByGpuFences() {
        val leases = RecordingLeases()
        val fences = object : StudioGpuMedia3SessionFenceController {
            override fun pollCompletedReads() = 0
            override fun finishAndReleaseTokens(textureTokens: List<Long>) = 0
            override fun finishAndReleaseAll() = 0
        }
        val session = StudioGpuMedia3CompositorSession(
            inputIds = listOf(0, 1), leases = leases, fences = fences,
            publisher = RecordingPublisher(),
            layerConfigsAt = { listOf(StudioGpuMedia3BlendLayerConfig(0, 0), StudioGpuMedia3BlendLayerConfig(1, 1)) }
        )
        val queued = RecordingProducer()
        assertEquals(StudioGpuMedia3OfferResult.ACCEPTED, session.offerInputTexture(
            0, queued, GlTextureInfo(71, 171, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 11_000_000L
        ))
        assertEquals(1, leases.size())
        assertEquals(1, session.flush())
        assertEquals(listOf(11_000_000L), queued.released)
        assertEquals(0, leases.size())
        session.close()
    }

    @Test fun closeDirectlyReleasesBackPressuredBatchNotTrackedByGpuFences() {
        val leases = RecordingLeases()
        val fences = object : StudioGpuMedia3SessionFenceController {
            override fun pollCompletedReads() = 0
            override fun finishAndReleaseTokens(textureTokens: List<Long>) = 0
            override fun finishAndReleaseAll() = 0
        }
        val publisher = RecordingPublisher().apply { backPressure = true }
        val session = StudioGpuMedia3CompositorSession(
            inputIds = listOf(0, 1), leases = leases, fences = fences,
            publisher = publisher,
            layerConfigsAt = { listOf(StudioGpuMedia3BlendLayerConfig(0, 0), StudioGpuMedia3BlendLayerConfig(1, 1)) }
        )
        val first = RecordingProducer()
        val second = RecordingProducer()
        assertEquals(StudioGpuMedia3OfferResult.ACCEPTED, session.offerInputTexture(
            0, first, GlTextureInfo(72, 172, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 12_000_000L
        ))
        assertEquals(StudioGpuMedia3OfferResult.ACCEPTED, session.offerInputTexture(
            1, second, GlTextureInfo(73, 173, -1, 640, 480),
            ColorInfo.SDR_BT709_LIMITED, 12_000_000L
        ))
        assertEquals(2, leases.size())
        session.close()
        assertEquals(listOf(12_000_000L), first.released)
        assertEquals(listOf(12_000_000L), second.released)
        assertEquals(0, leases.size())
    }

}
