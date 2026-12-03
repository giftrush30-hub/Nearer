# Studio shared-scene preview and compositing completion plan

Status: implementation contract for the shared-scene migration. This document is not a claim that the preview or visual-parity work is complete.

## Current architecture

- Movie export now has a shared-scene implementation on the `studio/shared-filament-scene-runtime` branch: one Filament Engine, Scene, View, camera, resource pipeline and colour/depth target for the actor roster.
- The `studio/shared-filament-scene-runtime` branch now adds a multi-asset interactive preview session hosted by the existing `ModelViewer` SurfaceView, camera manipulator and swap chain. It uses the viewer's Engine and Scene but owns a separate gltfio loader pair for the additional assets; it does not reuse the export renderer's imported texture or Media3 EGL context. The preview's GLB normalization explicitly centers at ModelViewer's default orbit target `(0, 0, -4)`, matching its documented `transformToUnitCube()` convention.
- Movie export retains its dedicated shared Filament Engine/Scene and imports one RGBA8 output texture into Media3's GL context. Preview and export share the actor data, transform policy and bounded depth-plane policy, but still have separate native renderer lifecycles.
- Actor order is persisted by the actor store, but order metadata alone does not guarantee that a later actor visually covers an earlier actor in a depth-tested 3D scene. The preview label has therefore been changed to describe reordering without promising guaranteed foreground compositing.

## Preview migration design

Keep the two output backends explicit, and align their scene data and deterministic policies:

1. **Shared scene policy** — actor assets, independent animators, transforms, visibility windows and editor order must be deterministic and shared between preview/export. Each separately-owned AssetLoader must run its own `gc()` sweep during the render loop and after asset destruction; ModelViewer only collects its internal loader, not the preview session's additional loader.
2. **Export output** — Media3-compatible imported RGBA8 texture/render target. Keep the one-frame lease contract and release the lease before reconfiguration or teardown.
3. **Interactive preview output** — the branch uses ModelViewer's SurfaceView, SwapChain, camera manipulator and render loop. ModelViewer's documented contract says a detached SurfaceView invalidates the helper; its detach listener destroys the viewer and Engine. The Compose disposal path must close the multi-actor session before the view is permanently detached, and a fresh ModelViewer must be created for a newly composed preview. Confirm this ordering against the pinned Filament 1.75.1 artifact; never reuse a Media3 EGL texture ID in the preview.
4. **One frame clock** — export samples from composition PTS. The interactive preview now uses a pause-safe monotonic playback clock and honors each actor's selected animation window. Movie visibility fractions still require the actual composition duration and are therefore evaluated by the export scene loader, not guessed in the standalone character viewport.
5. **Incremental actor loading** — load new GLBs transactionally; retain existing actors on failure. File reads happen off the render thread; native uploads and Filament calls stay on the owner thread. The preview first preflights provider-reported file lengths against the 96 MiB aggregate compressed-source ceiling, then reads actors sequentially using the remaining aggregate budget. Bounded reads check coroutine cancellation after each 64 KiB chunk, so replacing or leaving the scene can stop a long import instead of waiting for every model. Providers without size metadata still use per-stream and aggregate read ceilings.
6. **Lifecycle** — stop frame callbacks before closing; call `Engine.flushAndWait()` before removing actor assets that may be referenced by submitted frames; detach assets from Scene; destroy assets and loaders; let ModelViewer own and destroy its view/targets/scene/renderer/swapchain/Engine after the additional session has closed. Every teardown path must be idempotent and owner-thread confined.

## Layering and overlap contract

A 3D depth buffer represents physical depth, not a 2D editor layer stack. Sorting actors by `zIndex` does not by itself make every later actor appear in front.

- Preserve actor ordering as editor metadata and use it consistently in preview/export.
- The current branch uses controlled depth planes rather than renderable priority: up to seven actors are offset by 0.06 world units per rank, centered around the origin, with +Z closer to the camera. Preview and export call the same pure depth planner.
- This is a 3D depth-staging mode, not guaranteed 2D compositing. Filament documents that renderable priority is coarse-grained, limited to 0–7, and applied separately to opaque and translucent objects; opaque objects are drawn before translucent objects regardless of priority. Do not describe priority or depth staging as a universal alpha-layer stack.
- Add visual regression fixtures for intersecting opaque meshes, transparent materials, alpha edges, equal z-order, reorder operations and visibility-window boundaries. If exact 2D layer semantics are required for all material types, a bounded multi-pass actor-target compositor remains a separate design task.
- Add regression fixtures for intersecting opaque meshes, transparent materials, alpha edges, equal z-order, reorder operations and visibility-window boundaries.

## Preview/export parity acceptance

- Same local GLB roster, transforms, actor order, animation selection, animation windows and visibility windows produce matching frames at the same PTS.
- Scrub, play, pause, reorder, add, replace and remove operations update the preview without leaking or recreating the entire Engine unnecessarily. Pause/resume must not advance hidden time; selected animation windows must match the actor's stored movie window.
- Repeated surface resize/recreation and repeated export setup/release leave no stale texture, swapchain, asset, or native handle. ModelViewer itself owns and destroys its SwapChain and Engine on SurfaceView detachment; the preview session must flush submitted frames and release its additional assets/loaders first.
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
