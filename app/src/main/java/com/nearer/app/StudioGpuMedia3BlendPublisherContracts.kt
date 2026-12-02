package com.nearer.app

import androidx.media3.effect.GlTextureProducer

/** GL-thread-bound renderer contract used by the Media3 batch publisher. */
internal interface StudioGpuMedia3BlendRenderer : AutoCloseable {
    fun initialize(outputWidth: Int, outputHeight: Int)
    fun render(layers: List<StudioGpuBlendPassLayer>): Int
}

/** Bounded output texture contract; implementations publish only after a capacity slot is reserved. */
internal interface StudioGpuMedia3OutputTexturePublisher : GlTextureProducer, AutoCloseable {
    val configuredWidth: Int
    val configuredHeight: Int
    fun availableSlotCount(): Int
    fun publish(sourceTextureId: Int, sourceWidth: Int, sourceHeight: Int, presentationTimeUs: Long): Boolean
}

