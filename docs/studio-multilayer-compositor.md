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

Research against the public AndroidX Media3 APIs (1.11.x) confirms an important integration boundary:

- `CompositionPlayer.Builder.setVideoGraphFactory(VideoGraph.Factory)` allows the preview player to receive a custom video graph. `MultipleInputVideoGraph.Factory` is the supported built-in multi-input graph.
- `MultipleInputVideoGraph` exposes `setCompositorSettings(VideoCompositorSettings)` and composition-level effects. Its default compositor is still a source-over compositor; settings control overlay geometry/alpha, not arbitrary per-layer blend equations.
- `Transformer.Builder.setVideoFrameProcessorFactory` is the export hook, but Media3 documents that compositions with multiple video sequences must use `DefaultVideoFrameProcessor.Factory`. Its public builder does not expose a custom `VideoCompositor.Factory`.
- `Composition.Builder.setVideoCompositorSettings` also configures the supported overlay settings; it does not install a custom fragment shader compositor.

References:
- [CompositionPlayer.Builder](https://developer.android.com/reference/androidx/media3/transformer/CompositionPlayer.Builder)
- [MultipleInputVideoGraph.Factory](https://developer.android.com/reference/androidx/media3/effect/MultipleInputVideoGraph.Factory)
- [VideoCompositor](https://developer.android.com/reference/androidx/media3/effect/VideoCompositor)
- [DefaultVideoCompositor](https://developer.android.com/reference/androidx/media3/effect/DefaultVideoCompositor)
- [Transformer.Builder](https://developer.android.com/reference/androidx/media3/transformer/Transformer.Builder)
- [DefaultVideoFrameProcessor.Factory.Builder](https://developer.android.com/reference/androidx/media3/effect/DefaultVideoFrameProcessor.Factory.Builder)

### Engineering consequence

Do not pretend that adding a `GlEffect` to each clip enables inter-layer Multiply/Screen/Overlay. A per-input effect cannot sample another input's texture. Preview can accept a custom `VideoGraph.Factory`, but Transformer multi-sequence export currently requires the default frame-processor factory.

The real blend-mode milestone therefore needs a shared Studio frame-graph contract and a custom multi-input GPU compositor. The export side must either use a future supported Media3 injection point or a dedicated local decode → GL composite → hardware encode/mux path. Keep the current Media3 source-over path as the safe fallback until preview/export pixel parity is demonstrated.

### Required implementation gates

1. Keep one deterministic frame plan for both preview and export, including z-order, timestamps, crop, transform, mask, opacity and blend mode.
2. Queue per-input textures by presentation timestamp; define bounded back-pressure and release ownership for every texture.
3. Composite in linear-light where supported, with explicit SDR/HDR policy and a tested GLES2 fallback for older Android devices.
4. Avoid full-resolution CPU readback. Keep masks and blend passes on the GPU.
5. Test identical frames from preview and export on physical Android hardware before enabling advanced blend modes by default.

This is an architecture constraint, not a claim that the custom compositor is already implemented.


## API clarification (Media3 1.11.1, checked 2026-12-01)

The public API does expose `androidx.media3.effect.VideoCompositor` as an implementable interface. It accepts input textures through `queueInputTexture`, source registration and end-of-input signals, and exposes output texture release. Therefore it is inaccurate to say that Media3 has no public custom compositor interface.

The actual restriction is the graph/factory integration boundary:

- `MultipleInputVideoGraph.Factory` accepts a `VideoFrameProcessor.Factory`, not a `VideoCompositor.Factory`. Its built-in graph therefore does not provide a constructor hook to replace its internal compositor directly.
- A custom `VideoGraph.Factory` can be supplied to `CompositionPlayer.Builder`; a Studio-owned graph can in principle own a custom `VideoCompositor`. This is a substantial graph implementation, not a small effect adapter.
- The public `VideoCompositor` interface is a texture producer/consumer contract. A correct implementation must manage GL thread affinity, texture lifetime callbacks, output texture delivery, synchronized timestamps, output capacity/back-pressure, input end signals and failure teardown.
- This does not remove the Transformer export limitation: the documented multi-sequence export path still relies on the default frame processor factory. Preview-only implementation would create preview/export mismatch and is not acceptable as completion.

### Updated implementation route

1. Implement a Studio-owned `VideoGraph.Factory` for preview and a standalone shared GL frame compositor core with deterministic input queues and texture ownership.
2. Keep the compositor core independent of Media3 adapters so a local decode → GL composite → hardware encode/mux export path can reuse the exact same blend shader and frame plan.
3. Add GLES instrumentation tests for queue pressure, timestamp pairing, cancellation, texture release and teardown before wiring it into the editor.
4. Keep advanced blend modes hidden/disabled in final export until preview and export use the same compositor core and match pixel-reference tests.

API references checked:
- [VideoCompositor interface](https://developer.android.com/reference/kotlin/androidx/media3/effect/VideoCompositor)
- [VideoCompositor.Listener](https://developer.android.com/reference/androidx/media3/effect/VideoCompositor.Listener)
- [MultipleInputVideoGraph.Factory constructors](https://developer.android.com/reference/androidx/media3/effect/MultipleInputVideoGraph.Factory)
- [Media3 1.11.1 release notes](https://developer.android.com/jetpack/androidx/releases/media3#1.11.1)

This clarification narrows the blocker: custom composition is technically possible through a Studio-owned graph, but the export path still needs a reusable local GL renderer rather than pretending a per-clip `GlEffect` is a multi-input compositor.
