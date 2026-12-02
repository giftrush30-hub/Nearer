# Studio custom Media3 VideoGraph contract

Status: the first custom multi-input graph/compositor implementation is present on `studio/custom-gpu-multi-input-video-graph` for CI review. It is not merged, has not passed CI yet, and is not evidence of preview/export pixel parity or physical-device GPU validation.

## Current verified state

- The GPU blend shader and ping-pong render targets exist.
- The Media3 frame synchronizer, producer leases, fence lifecycle, bounded output pool, and GL-thread session orchestration are integrated into `main`.
- The session accepts retained Media3 producer textures and publishes synchronized batches through an injected publisher.
- The timeline preview currently uses Media3's `MultipleInputVideoGraph.Factory` for Composition preview. Existing visual composition is still source-over.
- Transformer export is a separate pipeline. A custom preview graph does not automatically replace Transformer's frame processor or compositor.
- No custom `VideoGraph` implementation is present yet. No claim of preview/export parity is made.

## Public API boundary

Media3 1.11.1 exposes `VideoGraph.Factory.create(...)` and `supportsMultipleInputs()`. The graph contract includes input registration, input surfaces, stream registration, input-frame registration, end-of-input, output-surface configuration, output rendering, flush, redraw, and release.

The standard `MultipleInputVideoGraph` is final. Its factory accepts a `VideoFrameProcessor.Factory`, not a public compositor factory. Replacing the processor factory is not equivalent to replacing the graph's internal compositor. Do not use reflection, copy internal Media3 classes, or depend on private implementation details to force a custom compositor into that graph.

A real Studio graph must implement the public `VideoGraph` contract and own its lifecycle. It must be written against the exact Media3 1.11.1 signatures in the resolved dependency, not signatures copied from a different release.

## Required graph architecture

1. **Factory and capability**
   - Implement `VideoGraph.Factory`.
   - Return `supportsMultipleInputs() == true` only when all registered inputs are actually supported.
   - Validate input count and output color format before allocating GL resources.
   - Keep all graph instances isolated; do not share mutable EGL or renderer state across CompositionPlayer instances.

2. **Serialized GL ownership**
   - Create one dedicated GL executor/context per graph instance.
   - Marshal all texture access, lease changes, synchronizer calls, fence operations, renderer calls, output publication, and teardown onto that executor.
   - Never block the UI thread or Media3 listener executor waiting for GPU work.
   - Release all surfaces, textures, framebuffers, shader programs, fences, and leases exactly once.

3. **Inputs and stream lifecycle**
   - Implement input registration and provide one valid input Surface per registered index.
   - Implement stream registration with format, effects, timestamp offset, and input type.
   - Preserve the Media3 ordering rule: do not register a replacement stream for an input until the previous stream's final frame has been registered/queued.
   - Handle frame registration back-pressure without losing or double-releasing a frame.
   - Handle end-of-input independently for every input; a finished input must not prevent other inputs from draining valid queued frames.

4. **Frame synchronization and composition**
   - Convert incoming frames into retained producer leases before queueing their tokens.
   - Match frames using the synchronizer's explicit timestamp tolerance and deterministic input ordering.
   - Resolve per-frame z-order, transform, opacity, blend mode, masks, and background-replacement parameters from the timeline render plan.
   - Use the existing GPU blend renderer only on compatible textures in the same EGL context. Add an explicit texture import/copy stage where producer and compositor contexts differ.
   - Preserve source-over fallback for unsupported effects only when the UI clearly reports the fallback; never silently claim an unsupported blend mode was applied.

5. **Output and callbacks**
   - Implement output-surface changes, output-size negotiation, frame availability, render scheduling, and input-frame-processed callbacks according to Media3's contract.
   - Do not recycle an output texture until its consumer has finished with it.
   - Bound every queue and pool. On back-pressure, stop accepting or registering frames according to Media3's contract and resume when capacity returns.
   - Keep presentation timestamps monotonic and preserve the graph's configured timestamp offset.
   - Report processing errors through the appropriate graph/listener path and transition to a safe terminal state.

6. **Preview/export separation**
   - First connect and validate CompositionPlayer preview using the custom graph.
   - Keep Transformer export on its existing supported pipeline until a separate export renderer is implemented.
   - Do not describe preview as export parity. For export, select a supported path that can run the same render plan offline and produce a standards-compliant MP4 with synchronized audio.
   - Verify parity with deterministic synthetic fixtures before enabling the new path for user projects.

## Required tests before preview integration

- Factory capability and invalid-configuration tests.
- Input registration, surface readiness, and stream re-registration ordering.
- Two-input and multi-input synchronization with offset timestamps.
- Timestamp tolerance boundaries, stale-frame release, and non-monotonic rejection.
- Input-frame callback exactly-once behaviour.
- Back-pressure at input registration, renderer output, and output-surface consumption.
- Surface replacement while frames are queued.
- End-of-input for one input while others continue.
- Flush, redraw, release, and repeated release.
- Renderer failure, listener failure, and teardown after partial initialization.
- GLES instrumentation tests on real supported devices for shader output, texture orientation, alpha, color handling, and resource cleanup. JVM/Robolectric tests alone cannot validate actual GPU pixels.

## Additional Media3 lifecycle hazards confirmed from source/API review

- `OnInputFrameProcessedListener.onInputFrameProcessed(textureId, syncObject)` transfers a GL sync object whose ownership must be discharged: delete every non-zero sync object after the callback's synchronization/cleanup work. Do not copy the stock `MultipleInputVideoGraph` callback verbatim; its 1.11.1 implementation releases the compositor texture but does not delete this callback sync object. Upstream issue androidx/media#3519 documents a repeatable descriptor leak on Adreno during long multi-input processing.
- `VideoGraph.Listener.onOutputFrameAvailableForRendering(timeUs, isRedrawnFrame)` distinguishes normal queued output from a redraw. A redrawn frame is rendered directly and must not be passed to `renderOutputFrame` again. For manual rendering, call `renderOutputFrame` exactly once for each normal available frame; for automatic rendering, preserve the factory's automatic scheduling contract.
- A valid graph must accept a one-input composition as well as multiple inputs. The current Studio synchronizer/session/batch planner now support 1..8 inputs; retain this behaviour when the graph adapter is added.

## Required preview/export parity fixtures

Use deterministic generated test media (not user media) containing:
- opaque and transparent color bars;
- two overlapping moving shapes with known z-order;
- alpha ramps and all supported blend modes;
- chroma-key foreground over a still background;
- a moving video background;
- rotation, crop, scale, and off-canvas placement;
- audio clicks/beeps at known timestamps.

Compare decoded preview captures and exported frames at the same presentation timestamps. Define explicit tolerances for pixel/color differences and audio/video synchronization before enabling parity.

## Performance and safety gates

- No source media is overwritten or recompressed in place.
- No cloud service or AI processing is introduced.
- Pool sizes and maximum dimensions are checked before allocation; allocation failure falls back safely without crashing the editor.
- Measure frame latency, dropped frames, peak memory, and export throughput on supported physical devices before advertising HD capability or fast-save performance.
- Do not use emulator results as a substitute for physical GPU validation.

## Concrete implementation pipeline discovered in Media3 1.11.1 source

The public API supports a custom compositor without modifying Media3 internals. The extension point is not a compositor setter on `MultipleInputVideoGraph`; it is a custom `VideoGraph` that owns its own public `VideoCompositor` implementation.

The Media3 1.11.1 `MultipleInputVideoGraph` source provides a useful lifecycle blueprint:

1. Create a shared `GlObjectsProvider` and serialized GL executor for the graph instance.
2. Create one `DefaultVideoFrameProcessor` per registered input. Configure each processor with `DefaultVideoFrameProcessor.Factory.Builder.setTextureOutput(listener, capacity)` so decoded/processed input frames are delivered as `GlTextureProducer` + `GlTextureInfo` + presentation timestamp + sync object.
3. Implement the public `VideoCompositor` interface in NeaRer. It receives each input texture with its producer, color information, input index and timestamp; it must release every producer texture after the GPU has finished sampling it.
4. Use the NeaRer synchronizer/session and GPU blend renderer inside that compositor to match frames and render the z-ordered layers. Do not call Media3 callbacks from arbitrary threads; marshal them through the graph's serialized executor and the supplied listener executor as required.
5. Create a final `VideoFrameProcessor` for composition-level effects and output. Feed the compositor's output textures into it using texture input, and forward its output-size, frame-available, ended and error events to the `VideoGraph.Listener`.
6. Implement all `VideoGraph` methods by coordinating those processors and the custom compositor, including per-input stream registration, input-frame registration, surface readiness, end-of-input, output surface, manual/automatic rendering, flush, redraw, and release.

This avoids reflection and avoids modifying or copying Media3 private classes. The custom graph can reuse Media3's stable frame-processing stages while owning the composition stage where NeaRer's blend implementation belongs.

### Critical implementation details from source inspection

- `DefaultVideoFrameProcessor.Factory.Builder.setTextureOutput(...)` enables texture output; without it the processor does not produce compositor input textures.
- Texture output has a bounded capacity. Capacity exhaustion is back-pressure, not permission to drop producer ownership or recycle a texture early.
- `GlTextureProducer.Listener.onTextureRendered` includes a GL sync object. The consumer must wait/synchronize correctly before sampling, and call `releaseOutputTexture(presentationTimeUs)` only after sampling is complete.
- Important API distinction: the public `VideoCompositor.queueInputTexture(inputIndex, producer, texture, colorInfo, presentationTimeUs)` method does **not** accept a producer sync handle. The `DefaultVideoFrameProcessor.Factory.Builder.setTextureOutput` callback does receive `syncObject` as its fourth argument. A custom graph must preserve that callback value in its own internal hand-off (for example, a graph-private `queueInputTextureFromProcessor(..., syncObject)` entry point); it must not pretend the public `VideoCompositor` method carries the fence.
- Treat `syncObject == 0` as producer-fence creation failure when the callback supplied it. Do not silently convert that failure into `null` and sample anyway. When producer and compositor work are deliberately serialized on the same shared EGL context/executor, the graph may use that shared-context ordering contract instead of a cross-context wait. If contexts differ, require a valid shared sync object and wait before sampling; otherwise perform a safe texture import/copy or reject the configuration.
- The input lease owns each non-zero producer `syncObject` until the GL wait path explicitly takes ownership. Every other exit path—including unknown input, stale/unmatched frame, input back-pressure, failed batch planning, and graph shutdown—must delete the still-owned sync object before releasing the producer texture slot. The wait path must take it exactly once so lease cleanup cannot double-delete it. If the callback supplies `syncObject == 0`, reject the frame as a producer-fence failure, release the producer output slot, and never reinterpret zero as an absent fence.
- The stock `MultipleInputVideoGraph` demonstrates the shared-context route: its per-input texture-output callback receives the sync handle, but its compositor hand-off uses the shared GL executor/context and the public compositor method (which has no sync parameter). NeaRer's custom graph must make this choice explicit and test it rather than mixing the two synchronization models.
- The stock multi-input graph creates one pre-processor per input, a compositor, and a final composition processor. Its factory currently requires a `DefaultVideoFrameProcessor.Factory` and constructs `DefaultVideoCompositor` itself; that is why a custom `VideoCompositor` cannot be injected into the stock graph.
- The stock `DefaultVideoCompositor` documents SDR/same-`ColorInfo` constraints. NeaRer's custom compositor must explicitly define supported color formats and reject or safely fall back for unsupported HDR/mixed-color inputs.
- The graph's input surfaces are provided by the per-input processors. `registerInput` must create the processor and register its compositor source before accepting queued frames.

The blueprint is based on the public Media3 interfaces and the 1.11.1 release-branch implementation. It is a design reference only; NeaRer's custom graph/compositor remains unimplemented until code and CI prove otherwise.


## PR #377: first custom graph integration (under validation)

The branch `studio/custom-gpu-multi-input-video-graph` adds a real implementation attempt rather than another API blueprint:

- `StudioMultipleInputVideoGraph` adapts the public Media3 1.11.1 `VideoGraph` lifecycle and retains one `DefaultVideoFrameProcessor` preprocessor per input plus the composition-level processor.
- `StudioGpuMedia3VideoCompositor` replaces the stock compositor on GLES 3 devices and routes synchronized input textures through the already-integrated lease, fence, blend-batch, output-pool and session classes.
- The per-input texture-output callback's producer sync handle is preserved into the lease. A zero/invalid fence is rejected rather than sampled.
- Composition output sync handles are explicitly retired after the shared-context hand-off. The graph releases the composition processor before destroying the compositor output pool.
- The graph factory falls back to Media3's stock `MultipleInputVideoGraph` on devices reporting less than GLES 3.0. The custom GPU compositor also falls back to the stock source-over compositor for more than eight visual inputs.
- Layout opacity, transform and z-order are read from `StudioMedia3VideoCompositorSettings`.

### Known limits of this first integration

- The custom shader pipeline is currently SDR/RGBA8 only and requires matching input color information. HDR, mixed-color and greater-than-8-bit input remain unsupported by the custom GPU path; they must not be silently converted or advertised as preserved.
- The custom graph is wired into Movie Editor preview only. Transformer export still uses its supported stock composition compositor. Current source-over placement and effects should be comparable, but exact frame parity has not been measured.
- There is not yet a deterministic GPU pixel test suite for two-input overlap, alpha, crop, rotation, output orientation, and transition timestamps.
- The graph's stream-format changes, EOS under output back-pressure, surface replacement, and partial-initialization teardown still need targeted regression tests.
- A physical-GPU instrumentation smoke test has been added. It renders a known two-layer source-over fixture and checks the read-back pixel. CI compiles the instrumentation test APK but does not run it. No physical-device GPU result is claimed; the emulator remains intentionally unused.

### Alternative Media3 frame-processing API reviewed

Media3 1.11.1 also exposes `FrameProcessor.Factory` for CompositionPlayer and Transformer. CompositionPlayer's builder requires API 28+ for that path, and native HardwareBuffer helpers are required on API 32 and below. Media3's own demo uses `SimpleGlFrameProcessor` with `HardwareBufferJni`; its preview path is API 28+, while the demo gates its export frame-consumer mode to API 33+. This is a separate HardwareBuffer pipeline, not a way to inject a compositor into `MultipleInputVideoGraph`. NeaRer has not added that native helper library, so this branch keeps the existing GL-texture graph for preview and does not silently switch export to an unvalidated HardwareBuffer backend.


### Physical-device GPU smoke test

`StudioGpuBlendPassRendererInstrumentedTest` creates a GLES 3 pbuffer context, blends a solid blue background with a 50%-opacity red foreground, reads back the center pixel, and checks the expected red/blue mix and opaque alpha. It is intended to run on a real GLES 3 phone, not as an emulator substitute.

- CI compiles it with `assembleDebugAndroidTest`; it does not launch an emulator or execute the test.
- When a physical phone is available, run `./gradlew :app:connectedDebugAndroidTest`.
- This validates the blend shader's pixel output only. It does not yet prove full Media3 preview versus Transformer export parity.

## Outside-main branch consolidation audit

The Movie Editor-related branch sweep screened 80 candidate branches and compared the most relevant code paths against the current `main` tree. No safe, unique feature implementation was found that should be copied over the current mainline:

- Caption, crossfade, timeline editing, mesh-warp, replacement-background, muxer, project recovery, fast-save, export validation, and audio-cue branches were either already present or older than main.
- The particle-timeline branch had a separate canvas/emitter implementation, but main already contains a more complete particle overlay/preset path with bounded bitmap handling.
- The GPU blend, mask, frame-sync, compositor-session, and visual-render branches were already merged or superseded by the newer mainline files.
- Older branches were not merged wholesale because doing so would reintroduce stale code or duplicate current modules.

No branch was deleted. The audit was consolidation-only: keep main's newer implementation and only bring in missing work when it is demonstrably additive and compatible.
