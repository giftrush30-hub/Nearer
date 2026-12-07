# Shared preview and export compositor integration

## Video/background composition

The Film Studio timeline attaches the same `StudioMedia3VideoCompositorSettings` to the layered CompositionPlayer preview and final Transformer Composition when a replacement background is active.

- Sequence/input 0 is the keyed foreground video and is registered first.
- Sequence/input 1 is the replacement background and is registered second.
- Both currently fill the output frame.
- The foreground chroma-key effect creates transparent pixels; source-over alpha composition reveals the replacement background.
- The shared settings adapter keeps placement, scale, rotation and opacity defaults aligned.

Sequence registration order controls source-over ordering. Pure-plan z-index metadata does not reorder Media3 sequences by itself.

## GPU blend compositor

The custom GLES3 Media3 video compositor is integrated in main for supported devices. It provides the GPU blend path with bounded input/output texture ownership and blend planning. The GLES3 path is selected only where supported; older/unsupported devices retain the explicit fallback. The compositor's SDR RGBA8 behavior does not imply HDR preservation. Unsupported HDR paths must be rejected or handled explicitly rather than silently degraded.

## 3D actor export composition

A separate composition-level Filament effect is appended after the movie's existing composition effects when a local 3D scene is supplied to the export coordinator. It draws the composed base-video frame first, then each rendered actor texture in deterministic z-order using premultiplied-alpha source-over blending. Up to seven actors are supported alongside the base video layer.

The interactive editor preview now uses `StudioFilamentMultiActorPreviewSession`: it loads the saved actors as separate FilamentAsset instances into one ModelViewer Engine and Scene, keeps their individual transforms and animation state, and renders the shared scene once per display frame. Per-actor selection controls edit one character while the others remain visible. The final export still uses its separate Media3 composition-level Filament effect and off-screen renderer. Simultaneous multi-actor preview is implemented, but exact preview/export parity remains unproven until framing, alpha edges, depth/order and animation timing are compared on real output files and representative phones.

## Current limits and open acceptance

- The 3D overlay is SDR RGBA8 and rejects HDR input.
- The current 3D overlay uses a single outstanding multi-actor frame lease and conservatively calls `glFinish()` before releasing textures. This bounds in-flight actor frames but may constrain throughput.
- The 96 MiB aggregate GLB cap is a source-file import budget. Before native loading, shared-scene validation also estimates embedded RGBA8 texture storage with a full mip-chain allowance and enforces a separate 192 MiB aggregate decoded-texture estimate. This remains an estimate, not a total Filament/driver GPU-memory bound.
- The CPU pixel compositor remains a correctness/reference path for raster layers; it is not evidence that every editor operation runs on the GPU.
- Independent per-layer layout controls and full preview parity remain incomplete.
- Physical-phone export, alpha-edge inspection, A/V sync, sustained performance, memory/thermal behavior and cancellation testing remain required.

Track simultaneous multi-actor preview, parity and physical acceptance in [issue #413](https://github.com/giftrush30-hub/Nearer/issues/413). All media processing and model loading described here is local/offline and AI-free.
