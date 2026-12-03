# Studio shared-scene preview and compositing completion plan

Status: implementation contract for the shared-scene migration. This document is not a claim that the preview or visual-parity work is complete.

## Current architecture

- Movie export now has a shared-scene implementation on the `studio/shared-filament-scene-runtime` branch: one Filament Engine, Scene, View, camera, resource pipeline and colour/depth target for the actor roster.
- The Compose 3D preview on `main` still uses `ModelViewer`. That helper is single-model and replaces its current asset when another model is loaded. It is not the multi-actor preview.
- The shared export renderer imports an RGBA8 texture into the Media3 GL context. It is not yet a SurfaceView renderer and must not be attached to a preview surface by pretending the two surface/context lifecycles are identical.
- Actor order is persisted by the actor store, but order metadata alone does not guarantee that a later actor visually covers an earlier actor in a depth-tested 3D scene. The preview label has therefore been changed to describe reordering without promising guaranteed foreground compositing.

## Preview migration design

Implement a renderer/session abstraction with two explicit output backends and one shared scene owner:

1. **Shared scene owner** — owns Engine, Scene, AssetLoader, ResourceLoader, material provider, actor assets, per-actor animators, transforms and visibility windows. All Filament API calls stay on the owning GL thread.
2. **Export output** — Media3-compatible imported RGBA8 texture/render target. Keep the current one-frame lease contract and release the lease before reconfiguration or teardown.
3. **Interactive preview output** — a Filament SwapChain attached to the current Android Surface/SurfaceView through the supported Android surface lifecycle. Handle surface created, resized, destroyed, pause/resume and context loss explicitly. Do not reuse a Media3 EGL context or imported texture ID across unrelated contexts.
4. **One frame clock** — derive animation samples from the same composition PTS for all actors. Preview playback time and export PTS must use the same scheduling policy; scrubbing must sample a deterministic frame rather than accumulate animation deltas.
5. **Incremental actor loading** — load new GLBs transactionally; retain existing actors on failure. Read and validate files off the render thread, then upload/create native Filament resources on the owner thread.
6. **Lifecycle** — stop frame callbacks before closing; wait for outstanding frame work; detach assets from Scene; destroy assets and loaders; destroy view/targets/scene/renderer/swapchain; destroy Engine last. Every teardown path must be idempotent and owner-thread confined.

## Layering and overlap contract

A 3D depth buffer represents physical depth, not a 2D editor layer stack. Sorting actors by `zIndex` does not by itself make every later actor appear in front.

- Preserve actor ordering as editor metadata and use it consistently in preview/export.
- If coarse Filament renderable priority is used, document its limits: Filament exposes only priorities 0–7, and opaque and translucent renderables are ordered in separate passes. Priority is not a substitute for depth testing or a full 2D compositing stack.
- For guaranteed editor-layer semantics, define an explicit mode: either place actors on controlled depth planes with a documented camera convention, or render actor layers to separate bounded targets and composite them in editor order. Do not claim both physical 3D intersection and strict 2D layer ordering without a deliberate rendering model.
- Add regression fixtures for intersecting opaque meshes, transparent materials, alpha edges, equal z-order, reorder operations and visibility-window boundaries.

## Preview/export parity acceptance

- Same local GLB roster, transforms, actor order, animation selection, animation windows and visibility windows produce matching frames at the same PTS.
- Scrub, play, pause, reorder, add, replace and remove operations update the preview without leaking or recreating the entire Engine unnecessarily.
- Repeated surface resize/recreation and repeated export setup/release leave no stale texture, swapchain, asset, or native handle.
- Verify alpha edges on dark and light backgrounds; test normal/additive/multiply blend behavior and masks once they are wired into the shared-scene path.
- Capture deterministic pixel comparisons for representative fixtures. Allow only documented tolerances for GPU/driver differences.
- Verify export audio/video timestamps and actual MP4 playback separately; JVM policy tests do not establish native rendering correctness.

## Performance and device constraints

- Keep source GLB, decoded texture, render-target and actor-count budgets distinct. A compressed GLB byte cap is not a GPU-memory cap.
- Use bounded resolution and explicit backpressure; do not queue unlimited preview frames or retain multiple output leases.
- Prefer on-demand preview rendering while idle; pause rendering when the surface is hidden.
- Measure export duration, peak memory, thermal throttling and sustained frame throughput on representative low/mid/high Android devices before claiming fast export.
- Keep the no-cloud, offline-first path. No AI or remote rendering is part of this design.

## Merge gate

Do not mark the shared-scene PR ready or merge it until exact-head Android/JVM checks pass, native lifecycle/API review is complete, and the preview backend has its own validation. Physical-phone testing and final visual/audio MP4 acceptance remain user-owned and must be reported as not performed until the user completes them.
