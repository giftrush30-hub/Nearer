# Studio Filament off-screen export runtime design

## Research basis

The current app uses Filament 1.75.1 and Media3 1.11.1. The Filament Android sample `sample-texture-target` demonstrates rendering a Filament `View` into a `RenderTarget` backed by an RGBA_8888 Android `HardwareBuffer`, with GPU sampled-image and color-output usage. The sample also demonstrates an external-texture path. This is a better starting point for movie export than reading every rendered frame back into a CPU `ByteArray`.

References:
- Filament Android sample catalogue: https://github.com/google/filament/blob/main/android/samples/README.md
- Filament off-screen texture target sample: https://github.com/google/filament/tree/main/android/samples/sample-texture-target
- Filament RenderTarget API: https://google.github.io/filament/Filament.html#renderable
- Media3 VideoCompositor API: https://developer.android.com/reference/androidx/media3/effect/VideoCompositor
- Media3 GlTextureProducer.Listener API: https://developer.android.com/reference/androidx/media3/effect/GlTextureProducer.Listener
- Media3 Transformer editing guide: https://developer.android.com/media/implement/editing-app

## Recommended runtime shape

1. Create one Filament Engine, Scene, View, Camera, RenderTarget, color texture and depth attachment per export session. Do not recreate the Engine or target per frame.
2. Reuse the validated local GLB import path. Load the asset once; resolve actor IDs and embedded animation names before encoding starts.
3. For each `Studio3DAnimationExportPlan.frameAt(index)`, apply the exact animation-local time and actor transform on the Filament render thread.
4. Render into a bounded RGBA8 target. Prefer GPU-to-GPU interop using a supported HardwareBuffer/external-texture path; do not introduce full-frame CPU readback as the default.
5. Use the bounded `Studio3DExportFrameHandoff` contract to cap in-flight output textures, preserve exact PTS, and keep a texture alive until the downstream consumer has released its lease.
6. Composite the 3D layer with the movie using one documented alpha convention (premultiplied or straight, consistently applied) and the same z-order in preview and export.
7. Publish frames to Media3 through a supported public input/compositor integration. Do not depend on private Media3 implementation classes or reflection.
8. Destroy render targets, textures, imported HardwareBuffers, GL objects, Filament assets and Engine on their owning thread. On cancellation, stop producing frames, drain queued leases, and wait for in-flight GPU consumers before releasing their textures.

## Media3 synchronization constraints

- `VideoCompositor.queueInputTexture` accepts the producer, texture, color info and presentation timestamp; it does not accept a caller-supplied sync object.
- `GlTextureProducer.Listener.onTextureRendered` reports the output texture, PTS and a sync object inserted after the producer's final write. A zero sync object means fence creation failed.
- Therefore, never fabricate or forward a fence where the public API does not provide one. Fence ownership must follow the real producer callback and consumer release contract.
- `releaseOutputTexture(presentationTimeUs)` is the producer's output-texture retirement callback. A texture cannot be recycled merely because rendering was submitted.
- `DefaultVideoCompositor` documents source-over overlay ordering and SDR/same-ColorInfo restrictions. It is not a substitute for the custom Multiply/Screen/Overlay blend pipeline.

## Compatibility and quality gates

- Filament's Android sample is proof of an off-screen HardwareBuffer-backed RenderTarget path, not proof that the app's current Filament version, EGL context, Media3 GL executor and target devices can interoperate without extra import/synchronization code.
- The app currently pins Filament 1.75.1 and Media3 1.11.1. Do not upgrade either dependency as part of this bridge without a separate exact-head build/test pass and device regression check.
- Do not silently reduce user-selected output dimensions or source-media quality. If the required GPU interop is unsupported, report that 3D export profile as unavailable on the device.
- Keep frame buffers bounded to a small number of in-flight textures; never accumulate a movie's RGBA frames in RAM.
- Validate alpha edges, animation timing, audio sync, final MP4 duration/dimensions, cancellation and context loss on a physical phone before enabling the feature by default.

## Current implementation boundary

The app has deterministic 3D timeline planning, per-frame RGBA target sizing, bounded texture-lease hand-off and local GLB preview. It does not yet have the runtime Filament off-screen renderer, HardwareBuffer-to-Media3 interop adapter, 3D compositing effect, or a physical-device animated-GLB MP4 export test. This document is an implementation decision record, not a claim that those features are finished.
