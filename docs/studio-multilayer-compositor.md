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
