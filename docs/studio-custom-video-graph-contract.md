# Studio custom Media3 VideoGraph contract

Status: implementation design for the next renderer milestone. This document is not evidence that the custom graph or export path has been implemented.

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
