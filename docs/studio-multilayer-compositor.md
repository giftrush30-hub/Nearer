# Multi-layer video compositor layout

This module adds a graphics-independent layout planner and a Media3 VideoCompositorSettings adapter for composition-sequence layout.

## Supported layout operations

- Normalized rectangle placement in Media3 normalized device coordinates (-1..1).
- Independent X/Y scale derived from rectangle bounds.
- Rotation normalized into 0..360 degrees.
- Alpha/opacity from 0..1.
- Deterministic z-index ordering in the pure plan.
- Bounded to 32 visual inputs, with duplicate-ID and invalid geometry rejection.

The Media3 adapter maps each sequence input ID to StaticOverlaySettings, including frame anchor, background anchor, scale, rotation and alpha. Unknown input IDs fall back to the default full-frame placement.

## GPU mask effect

Per-layer rectangle, ellipse and polygon masks now have a separate Media3 GlEffect. It creates one combined alpha texture per input-size configuration and samples that texture in the GPU shader for every frame. Up to eight masks intersect in one pass, with inversion and feathering supported. This mask pass is wired through StudioVisualRenderBridge for the same per-item preview/export effect chain.

## Important integration boundary

The adapter is not a general custom multi-input compositor. It still uses source-over alpha composition for independent video sequences. The GPU mask effect operates on one sequence at a time; it does not implement Multiply, Screen, Overlay, Add, Darken or Lighten between separate video layers. Those blend modes remain available in the CPU reference compositor and require a custom multi-input GPU compositor path.

This uses Media3 1.11.1 VideoCompositorSettings, which Android documents as beta and subject to API changes. A caller must not assume z-index ordering changes Media3 sequence registration order automatically.

All planning and rendering are local. No AI, network, cloud, or backend services are used.

## Custom multi-input compositor implementation decision

Research against the public AndroidX Media3 APIs (1.11.x) confirms:

- `CompositionPlayer.Builder.setVideoGraphFactory(VideoGraph.Factory)` allows the preview player to receive a custom video graph. `MultipleInputVideoGraph.Factory` is the supported built-in multi-input graph.
- `MultipleInputVideoGraph` exposes `setCompositorSettings(VideoCompositorSettings)` and composition-level effects. Its default compositor is still source-over; settings control overlay geometry/alpha, not arbitrary per-layer blend equations.
- The public `VideoCompositor` interface is implementable and accepts/relinquishes GL textures, but `MultipleInputVideoGraph.Factory` accepts a `VideoFrameProcessor.Factory`, not a `VideoCompositor.Factory`. A Studio-owned graph is needed to own a custom compositor.
- `Transformer.Builder.setVideoFrameProcessorFactory` is the export hook, but Media3's multi-sequence export path still relies on the default frame processor factory. Preview-only custom rendering would create preview/export mismatch.

References:
- [CompositionPlayer.Builder](https://developer.android.com/reference/androidx/media3/transformer/CompositionPlayer.Builder)
- [MultipleInputVideoGraph.Factory](https://developer.android.com/reference/androidx/media3/effect/MultipleInputVideoGraph.Factory)
- [VideoCompositor](https://developer.android.com/reference/androidx/media3/effect/VideoCompositor)
- [DefaultVideoCompositor](https://developer.android.com/reference/androidx/media3/effect/DefaultVideoCompositor)
- [Transformer.Builder](https://developer.android.com/reference/androidx/media3/transformer/Transformer.Builder)

## Runtime synchronization foundation (new)

`StudioGpuFrameSynchronizer` is a pure Kotlin, bounded frame scheduler intended to sit between Media3's input texture callbacks and a Studio-owned GL compositor:

- Uses the first registered input as the output cadence/primary clock.
- Holds at most three queued texture tokens per input by default; a full queue returns back-pressure without taking ownership of the rejected token.
- Matches every input to the primary presentation timestamp within a configurable tolerance (default 1 ms).
- Drops stale secondary frames or stale primary frames deterministically and returns every discarded token to the caller for GL texture release.
- Rejects unknown/ended inputs and non-monotonic timestamps; end-of-input drains impossible unmatched primary frames rather than waiting forever.
- `release()` drains all still-owned tokens exactly once. The caller remains responsible for releasing these tokens on the correct GL executor.

The scheduler is covered by JVM tests for tolerance boundaries, stale-frame selection, back-pressure, monotonicity, ended streams and release ownership. It does not yet allocate GL textures, run shaders, implement a Media3 VideoGraph, or encode/export frames. Those remain separate required steps.

## Required implementation gates

1. Implement the Studio-owned `VideoGraph.Factory` and connect the synchronizer to Media3's `VideoCompositor` texture lifecycle.
2. Implement GPU ping-pong blend passes for NORMAL, ADD, MULTIPLY, SCREEN, OVERLAY, DARKEN and LIGHTEN without full-resolution CPU readback.
3. Reuse the same GL core and deterministic frame plan in preview and a local hardware encode/mux export path.
4. Define SDR/HDR behavior, GLES2 fallback, cancellation, bounded output capacity and failure-safe teardown.
5. Verify preview/export pixel parity and sustained memory/thermal behavior on physical Android devices before enabling the advanced modes by default.

This is a synchronization foundation, not a claim that the custom compositor or Movie Editor is complete.


## Shared GLES2 blend shader foundation (new)

`StudioGpuBlendShaderProgram` now contains a reusable GLES 2.0 vertex/fragment shader pair and a context-bound compile/link helper. The fragment shader accepts two normalized RGBA `GL_TEXTURE_2D` inputs, opacity and the stable blend-mode code, then applies the same straight-alpha source-over equation as `StudioGpuBlendReference` for NORMAL, ADD, MULTIPLY, SCREEN, OVERLAY, DARKEN and LIGHTEN.

The helper compiles and links on the caller's current GL context, reports shader/program logs on failure, deletes intermediate shader objects, validates all required attribute/uniform locations, and exposes explicit program deletion. It deliberately does not own a GL thread, textures, framebuffers, viewport, draw call, Media3 input callbacks or encoder. The future compositor adapter must normalize Media3 input textures to 2D RGBA textures and call this shader from its owned GL executor.

JVM tests verify stable mode codes, shader inputs/uniforms, all blend equations, straight-alpha math and GLES2 shader syntax declarations. These tests do not compile the shader on a GPU; an EGL/GLES integration test and physical-device pixel comparison remain required before production use.

This is a shader-program foundation, not yet an active preview/export renderer. The existing source-over preview/export path remains the safe path until the custom graph and shared export renderer are wired and verified.


## Executable GLES2 ping-pong blend pass (new)

`StudioGpuBlendPassRenderer` is the first actual draw executor for the shared shader. On its initializing GL thread and current EGL context it:

- Compiles the shared GLES2 blend program and allocates two RGBA output textures with attached framebuffers.
- Checks the device's maximum texture dimension, the existing 16-megapixel safety bound, and a 96 MiB budget for the two RGBA8888 ping-pong targets (which still leaves input/source textures outside that budget).
- Clears a transparent starting target, then draws each back-to-front source layer into the alternate framebuffer (ping-pong), avoiding sampling from the framebuffer currently being written.
- Applies each layer's opacity and one of the seven stable blend-mode codes without CPU pixel readback.
- Checks framebuffer completeness and drains/reports GLES errors; it rejects invalid texture IDs, unsupported modes, non-finite/out-of-range opacity, oversized layer batches and feedback-loop aliases.
- Enforces one-thread ownership, cleans up partially allocated texture/framebuffer pairs on allocation failure, and explicitly deletes its GL resources on that same thread.

The returned texture is renderer-owned and remains valid only until the next render or renderer close. Input textures remain producer-owned and must already be normalized RGBA `GL_TEXTURE_2D` textures in the same EGL context. The renderer owns GL state on a dedicated context; it does not restore arbitrary caller GL state.

JVM tests cover request preflight (dimensions, texture IDs, opacity, mode codes and layer count). They do not create an EGL context or execute GPU draws. GPU shader compilation, framebuffer rendering, alpha pixel parity, texture orientation, context-loss recovery and sustained performance still require EGL/GLES integration and later physical-device checks.

**Not yet integrated:** Media3's `VideoCompositor` callback adapter, producer texture lease/fence handling, custom `VideoGraph.Factory`, preview graph hookup and shared export encoder path. Existing source-over preview/export remains the active safe route. Do not enable this renderer in the user-facing editor until those paths and parity tests are complete.


## Media3 input texture lease ownership (new)

`StudioGpuMedia3InputLease` now preserves each queued input's Media3 producer, `GlTextureInfo`, `ColorInfo`, input ID and presentation timestamp. It exposes the texture ID and dimensions without taking ownership of the underlying GL texture. `releaseOnGlThread()` calls the producer's `releaseOutputTexture(presentationTimeUs)` exactly once; it does not delete the producer-owned texture or release its `GlTextureInfo` directly.

`StudioGpuMedia3LeaseRegistry` maps synchronizer tokens to those leases, rejects duplicate tokens, and drains/release-all deterministically. Its release methods must be called by the compositor's GL executor after the last GPU read. It does not dispatch threads or claim to wait for GPU completion itself.

JVM tests use a recording producer to verify metadata retention, exactly-once release, duplicate token rejection, and registry draining. The actual Media3 graph callback wiring is still not implemented. Media3's public `VideoCompositor.queueInputTexture` API provides the producer, texture info, color info and timestamp; the compositor must retain these until its GL work has completed, then release the producer slot. See the official [VideoCompositor API](https://developer.android.com/reference/androidx/media3/effect/VideoCompositor) and [GlTextureInfo API](https://developer.android.com/reference/androidx/media3/common/GlTextureInfo).


## Media3 cross-context fence lifecycle (new)

`StudioGpuMedia3FenceLifecycle` adds explicit cross-context synchronization for sources that actually supply a GLsync handle. It requires an OpenGL ES 3.0 context shared with the producer context:

- `awaitProducerWrite(syncObject)` rejects zero/invalid supplied fence handles and queues `glWaitSync` before sampling. A supplied zero handle is a hard failure; absence of a handle is represented separately as `null`.
- After the blend draw, `fenceConsumedInputs(tokens)` inserts a consumer fence and flushes the command stream. Producer slots remain retained.
- `pollCompletedReads()` performs non-blocking `glClientWaitSync` polling. Only a signaled consumer fence permits producer output release. Timed-out fences remain pending; failed/unknown statuses fail closed.
- Release failures remain queued for retry. Shutdown uses one deliberate `glFinish` before draining pending fences and all remaining leases; this blocking path is for teardown, not every preview frame.

The fence tracker is a lifecycle primitive, not yet a connected Media3 `VideoCompositor` implementation. Important API distinction: Media3 `VideoCompositor.queueInputTexture` supplies the producer, texture info, colour info and timestamp, but **does not supply a producer syncObject**. The separate `GlTextureProducer.Listener.onTextureRendered` callback does supply a syncObject. Therefore a future `VideoCompositor` adapter must not invent an input fence; it must use the same shared-context/serialized GL-executor ownership contract as Media3's own `DefaultVideoCompositor`, and only call `awaitProducerWrite` when an upstream callback genuinely provides a sync handle. The adapter still needs to coordinate frame synchronization, blend rendering, consumer-fence retention, output publication and producer release. Existing source-over preview/export remains the active production path.

The Media3 listener contract defines `syncObject` as a GL sync inserted after the producer's last write, with zero meaning `glFenceSync` failed; Android GLES30 exposes server-side `glWaitSync`, `glFenceSync` and non-blocking `glClientWaitSync`. See the official [Media3 texture listener API](https://developer.android.com/reference/androidx/media3/effect/GlTextureProducer.Listener) and [Android GLES30 API](https://developer.android.com/reference/android/opengl/GLES30).


## Synchronized Media3 batch execution bridge (new)

`StudioGpuMedia3BlendBatchPlanner` converts one synchronizer batch plus its retained Media3 leases into a validated, back-to-front GPU render plan. It requires exact agreement between frame IDs and layer configurations, validates lease identity/timestamps, enforces the 1 ms batch cadence, requires distinct producer textures/tokens, validates any supplied producer fence, rejects mixed ColorInfo, HDR and >8-bit input batches (current render targets are SDR RGBA8), and sorts by z-index with input ID as a stable tie-breaker.

`StudioGpuMedia3BlendBatchProcessor` now executes the runtime sequence for one batch:

1. Resolve every frame token to its retained Media3 input lease.
2. Validate the complete batch before issuing GL work.
3. Queue a producer-fence wait only for inputs that explicitly carry a producer sync handle; ordinary `queueInputTexture` inputs use the graph's shared-context serialized path.
4. Render the ordered texture layers through `StudioGpuBlendPassRenderer`.
5. Insert a consumer fence for all sampled tokens; the lease registry retains those slots until the consumer fence signals.
6. Return the rendered texture ID and primary timestamp to the future graph publisher.

If a GL step fails, it invokes scoped `glFinish` recovery for that batch and releases its producer slots; unrelated pending batches remain tracked. The graph still owns output texture publication, downstream output-slot lifecycle, and Media3 listener callbacks.

This is now an executable batch-processing bridge, but it is **not yet a complete VideoCompositor/VideoGraph adapter** and does not switch the user-facing preview or export route. Output texture publication and graph lifecycle remain separate work. The planner has JVM tests for ordering, exact input matching, lease identity, timestamp tolerance, opacity/mode validation, optional fence handling and texture/token alias rejection.


## Bounded Media3 output texture producer (new)

`StudioGpuMedia3OutputTexturePool` provides the downstream half of the texture lifecycle. It owns a small pool of RGBA output textures/FBOs, copies the rendered GPU texture into a free slot with `glCopyTexSubImage2D` (no CPU readback), inserts a GLES3 output fence, and publishes the slot through Media3's `GlTextureProducer.Listener.onTextureRendered`. The downstream consumer returns a slot with `releaseOutputTexture(presentationTimeUs)`; repeated timestamps are tracked as FIFO queues.

The pool applies bounded back-pressure: `publish` returns false when all slots are still held downstream. Capacity is 1–4 and allocation is capped at 64 MiB; this deliberately means 4K output uses one slot rather than two. The pool does not recycle outstanding outputs on flush, and refuses to close while downstream still owns slots. A caller must stop/flush the consumer and wait for its releases before destroying the pool.

`StudioGpuMedia3OutputPoolPolicy` has JVM tests for 1080p multi-slot use, 4K single-slot use, over-budget rejection and invalid capacities. The GL copy, fence callback and real downstream release loop still need EGL/GLES integration tests. This output producer is a primitive; the full VideoCompositor must still coordinate it with frame batches and Media3 graph lifecycle.


## Media3 1.11.1 integration audit (official source inspection)

The app pins Media3 1.11.1. The current public API/source has an important integration limitation:

- `MultipleInputVideoGraph.Factory` accepts a `VideoFrameProcessor.Factory`, but the implementation constructs `DefaultVideoCompositor` internally. It does not accept a custom `VideoCompositor.Factory`.
- `DefaultVideoCompositor` itself creates a shared EGL context on its executor, queues input frames, draws them, emits an output `GlTextureProducer.Listener` callback with a sync fence, and releases producer input slots after the draw. Its setup requests OpenGL ES 2.0.
- `VideoCompositor.queueInputTexture` does not carry a producer `syncObject`; the sync object appears on the separate `GlTextureProducer.Listener.onTextureRendered` output callback. This is why the input lease's explicit fence is optional. A direct compositor adapter must follow the shared-context serialized command path rather than fabricate an input fence.
- To install Studio's custom compositor in preview/export, NeaRer needs a Studio-owned `VideoGraph.Factory` (or an equivalent custom graph implementation) that owns input preprocessors, composition frame processor, output back-pressure, timestamps, surface lifecycle, flush/end/release, and the custom compositor. Merely setting `VideoCompositorSettings` on `MultipleInputVideoGraph` cannot replace its internal compositor.

The source inspection was performed against the AndroidX Media3 release source. The relevant public contracts are the [VideoGraph.Factory API](https://developer.android.com/reference/androidx/media3/common/VideoGraph.Factory), [VideoCompositor API](https://developer.android.com/reference/androidx/media3/effect/VideoCompositor), [MultipleInputVideoGraph API](https://developer.android.com/reference/androidx/media3/effect/MultipleInputVideoGraph), and [GlTextureProducer.Listener API](https://developer.android.com/reference/androidx/media3/effect/GlTextureProducer.Listener).

**Current safe boundary:** the GPU renderer, frame/lease processor and output producer now exist as separately testable primitives. The custom graph is still not implemented, so none of these primitives is wired into the active editor or Transformer export. Existing source-over behavior remains the active production route.


## Render-to-output publication coordinator (new)

`StudioGpuMedia3FrameOutputPipeline` joins the validated batch processor and output texture producer. It checks output-slot availability before consuming a synchronized batch, returns explicit `OUTPUT_BACK_PRESSURE` without consuming that batch when the pool is full, and otherwise renders then publishes the output texture with the batch's primary timestamp. It requires all GL-owned collaborators to share one serialized GL executor and validates that renderer and output-pool dimensions match exactly. Since output releases can only increase free capacity, the preflight remains valid under the pool's release callback behavior.

This closes the per-batch path from a synchronized set of retained Media3 inputs through GPU blend execution to a Media3 output texture callback. It still does not own the VideoCompositor's cross-thread input queues, graph factory, input stream lifecycle, output-surface handling, or preview/export selection.


## Per-layer position, scale and rotation in GPU passes (new)

The GPU renderer now accepts a 4×4 transformation matrix per input layer. Each pass first copies the full backdrop into the alternate ping-pong target, then draws the transformed overlay quad into that same target. This preserves pixels outside the overlay bounds while keeping the blend equation and opacity active only over the transformed layer. The shader's vertex stage applies the matrix; there is no CPU frame readback.

`StudioGpuOverlayTransformPlanner` implements Media3's overlay-matrix order: background anchor, overlay/background aspect correction, scale, overlay anchor, aspect-correct rotation, and final scale. The batch planner computes this matrix using each input texture's dimensions and the configured output dimensions, then passes it to the GLES renderer. Invalid dimensions, anchors, zero scales, rotation values or non-finite matrices are rejected before drawing. Negative scale is supported for mirroring; Media3 alphaScale values above 1 are accepted and clamped by the shader as Media3's alpha scaling semantics require.

This brings position/scale/rotation into the same GPU blend path as the seven blend modes. It does not yet include arbitrary masks, per-pixel effects or complete preview/export graph wiring. Matrix tests use Robolectric; actual GLES rasterization, orientation and pixel-parity checks still require EGL integration.


The batch layer config also now has a direct `fromOverlaySettings` adapter. It copies Media3's alpha scale, background anchor, overlay anchor, scale and rotation into the GPU batch config, while retaining the caller's blend-mode code and z-index. This means the existing `StudioMedia3VideoCompositorSettings` layout values can be translated without re-deriving their geometry in a future graph adapter.


## Combined GPU memory guard (new)

The render-to-output pipeline now validates the combined allocation, not just each component independently: two RGBA8 ping-pong targets plus the configured RGBA8 output slots must fit within a 128 MiB total GPU budget. This prevents a renderer configuration and a separately valid output pool from jointly exceeding the mobile memory ceiling. The arithmetic is overflow-safe, and the pipeline also verifies exact renderer/output-pool dimensions. JVM tests cover Full HD with four slots, 4K with one slot, over-budget combinations and invalid/overflow-sized dimensions.


## Serialized Media3 compositor session orchestration (new)

`StudioGpuMedia3CompositorSession` now owns the runtime hand-off between the bounded frame synchronizer, retained Media3 input leases, GPU fence lifecycle and output publisher. The session is deliberately constructed and called on one serialized GL executor:

- `offerInputTexture` retains the producer slot before queueing its token. Unknown, ended, non-monotonic and over-capacity inputs are returned immediately to their producer on the GL thread.
- `drain` polls completed GPU reads, releases synchronizer-discarded frames, and publishes ready batches in primary-input timestamp order.
- When the output pool reports back-pressure, the exact synchronized batch remains pending with all producer leases retained. A graph adapter must call `drain` again after downstream releases an output slot.
- `signalEndOfInput` allows the synchronizer to discard frames that can no longer match a completed input.
- `close` stops accepting frames and uses the fence controller's blocking teardown path before asserting that no producer leases remain.

The session accepts small interfaces for its lease store, fence controller and batch publisher so ownership, back-pressure and shutdown can be tested without a live EGL context. It is an executable orchestration boundary, **not** a Media3 `VideoCompositor` or `VideoGraph` implementation. The existing source-over path remains active until the graph is connected.

## Media3 1.11.1 custom graph integration decision

The Media3 1.11.1 source audit confirms that `MultipleInputVideoGraph.initialize()` constructs `DefaultVideoCompositor` directly; its factory accepts a `DefaultVideoFrameProcessor.Factory`, not a `VideoCompositor.Factory`. Therefore it cannot be configured to use Studio's renderer by passing a different compositor factory. `MultipleInputVideoGraph` is final, so subclass replacement is not available either.

The supported extension point is `CompositionPlayer.Builder.setVideoGraphFactory(VideoGraph.Factory)`. A production custom graph must implement the complete `VideoGraph` contract: input registration/surfaces, input-stream registration, texture/bitmap/frame queueing, composition effects and settings, output-surface lifecycle, render scheduling, flush, end-of-input, redraw/timestamp reporting and release. It must also preserve Media3's input-frame processed callbacks and output listener ordering. This is a distinct integration project, not a safe one-method adapter.

Official source references:
- [Media3 1.11.1 VideoGraph.java](https://github.com/androidx/media/blob/1.11.1/libraries/common/src/main/java/androidx/media3/common/VideoGraph.java)
- [Media3 1.11.1 MultipleInputVideoGraph.java](https://github.com/androidx/media/blob/1.11.1/libraries/effect/src/main/java/androidx/media3/effect/MultipleInputVideoGraph.java)
- [CompositionPlayer.Builder.setVideoGraphFactory](https://developer.android.com/reference/androidx/media3/transformer/CompositionPlayer.Builder#setVideoGraphFactory(androidx.media3.common.VideoGraph.Factory))
