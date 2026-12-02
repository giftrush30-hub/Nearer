# NeaRer Movie Editor Media3 preview graph

Status: the custom VideoGraph adapter is implemented in `StudioMultipleInputVideoGraph.java`. It delegates frame composition to Media3's `DefaultVideoCompositor`; it does not install NeaRer's experimental GPU blend renderer into the active preview path.

## Why this is the selected architecture

Media3's stock `DefaultVideoCompositor` already handles the difficult multi-input timeline semantics: it waits for enough secondary frames, selects the nearest frame to the primary input timestamp, retains/reuses secondary frames when appropriate, handles different source frame rates, and updates output dimensions from the actual frames being composited.

A replacement synchronizer that consumes one frame from every input only when timestamps are within a narrow tolerance is not equivalent. It can stall or drop frames for common 24/30 fps combinations and when one sequence ends before another. The custom GPU renderer foundation in NeaRer is therefore not substituted into this path until it can reproduce Media3's frame-selection and retention contract exactly.

The chosen graph keeps Media3's supported compositor and adds explicit ownership handling for GL sync objects. This is safer than shipping a custom compositor that could degrade normal editing.

## Graph implementation

- `StudioMultipleInputVideoGraph.Factory` implements the public Media3 `VideoGraph.Factory` contract and is used by Movie Editor `CompositionPlayer` preview.
- It follows the Media3 1.11.1 multi-input graph lifecycle while using public APIs; it does not use reflection or access private Media3 classes.
- All input processors, the default compositor, and the final composition processor share one EGL context and serialized GL executor on GLES 3-capable devices.
- Devices without GLES 3 use Media3's stock `MultipleInputVideoGraph.Factory`.
- The compositor remains `DefaultVideoCompositor`, preserving its nearest-frame selection, secondary-frame reuse, end-of-input, and per-batch output-size behavior.
- The timeline's existing `VideoCompositorSettings`, overlays, chroma-key effect, replacement-background layout, manual masks, warp effects, captions and audio processing remain in place.

## GL sync-object ownership

1. **Input processor output:** the texture callback's non-zero sync object is not accepted by the public `VideoCompositor.queueInputTexture` API. The graph serializes producer and compositor work on the same shared EGL context, queues the texture, then deletes the callback sync object. Same-context command ordering is the synchronization contract; no cross-context sampling is permitted.
2. **Compositor output:** the compositor output callback's sync object is deleted after the output texture is queued into the composition processor on the same context.
3. **Composition processor input completion:** the `OnInputFrameProcessedListener` sync object is waited on and deleted before releasing the compositor's output texture.
4. Every non-zero sync object has one explicit cleanup path. Zero is not treated as a valid sync handle.

## Preview and export

- Preview uses `CompositionPlayer` with `StudioMultipleInputVideoGraph.Factory` and Media3's `DefaultVideoCompositor`.
- Export continues through Media3 Transformer, which uses the supported composition pipeline and stock compositor.
- This avoids having two unrelated custom composition algorithms. The same timeline composition and compositor settings are supplied to preview and export.
- No pixel-perfect preview/export comparison on a physical phone is claimed. The current change protects the compositor algorithm and resource lifecycle; device validation is still required before claiming measured parity.
- Untouched eligible MP4 projects retain the existing no-reencode copy path. Edited movies still require encoding; fast save is not promised for every edit.

## GPU renderer foundation

NeaRer's GLES blend renderer, input lease/fence lifecycle, bounded output pool and batch planner remain in the repository as a separate foundation. They are not wired into the active Movie Editor preview by this PR. Connecting them later requires reproducing Media3's nearest-frame selection, frame reuse, per-batch output-size changes, back-pressure and end-of-input behaviour, plus preview/export verification.

## Validation gates

- JVM/Robolectric and Android manifest checks must pass on the latest PR head.
- The independent debug APK build must pass; no APK needs to be downloaded for this validation.
- Android lint is diagnostic because the repository has unrelated existing lint findings. New graph-specific findings must be resolved.
- No emulator run is required or claimed.
- No physical-phone GPU run is claimed. The user can test on a physical phone when ready.

## Outside-main branch consolidation audit

The Movie Editor-related branch sweep screened 80 candidate branches and compared the relevant implementation paths against current `main`. No safe, unique feature implementation was found that should be copied wholesale:

- Caption, crossfade, timeline editing, mesh-warp, replacement-background, muxer, project recovery, fast-save, export validation and audio-cue work were already present or older than main.
- The particle-timeline branch had a separate canvas/emitter implementation, while main already contains a more complete particle overlay/preset path with bounded bitmap handling.
- GPU blend, mask, frame-sync and compositor-session foundations were already merged or superseded by newer mainline files.
- Older branches were not merged wholesale because doing so would reintroduce stale code or duplicate current modules.

No branch was deleted. The audit was consolidation-only: preserve main's newer implementation and only bring in missing work when it is demonstrably additive and compatible.
