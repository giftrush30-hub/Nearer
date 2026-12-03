# Studio shared Filament scene: implementation contract

Status: architecture decision for the next renderer integration. This document is not a claim that the renderer has already been implemented.

## Why this change is required

The current export path is:

`StudioFilamentMovieGlEffect` -> `StudioFilamentMultiActorFrameRenderer` -> one `StudioFilamentOffscreenFrameRenderer` per actor -> draw each actor texture over the base video.

Each per-actor renderer creates its own Filament Engine, Renderer, Scene, View, Camera, light, output texture, depth texture, RenderTarget, MaterialProvider, AssetLoader, and ResourceLoader. The current policy multiplies colour+depth target bytes by actor count. This is bounded, but it duplicates the full native rendering stack and means the characters are never rendered as one shared scene.

The interactive preview is a separate single-model `ModelViewer` flow. It destroys the selected model before loading another. It therefore cannot show the saved actors simultaneously. The preview and export are not equivalent.

## Decision

Use one Filament session per preview/export GL context. The session owns exactly one:

- Engine, Renderer, Scene, View and Camera
- shared light/environment
- output colour texture, depth texture and RenderTarget
- UbershaderProvider, AssetLoader and ResourceLoader

The session owns a bounded ordered collection of actor records. Each record contains the actor ID, FilamentAsset, that asset instance's Animator, animation-name-to-index mapping, normalized root transform, user transform, z-order, and movie visibility interval.

Load separate GLB assets with the same AssetLoader / Engine and add their entities to the same Scene. Keep each asset independently animated through its own FilamentInstance Animator. Apply each actor's root transform independently. For a requested movie PTS, evaluate all visible actors at that exact PTS, update their bone matrices, then render the scene once to the one RGBA8 output target. Return one scene-frame texture lease, not one texture lease per actor. The downstream compositor blends that single scene texture over the base video.

This is the key API pattern documented by upstream Filament: AssetLoader creates assets; Scene accepts each asset's entities; each FilamentInstance has its own Animator; the sample demonstrates independent instance animation in one scene.

## Resource and ownership invariants

1. All Filament calls, resource loading, rendering, fence handling, and destruction stay on the initializing GL thread with its EGL context current.
2. Load is transactional. Until the new actor is fully parsed, resource-loaded, normalized, and attached, existing actors remain unchanged. On failure, remove any partially attached entities and destroy only the failed asset.
3. One frame lease may be outstanding for the single output texture. Do not render into it again or destroy it until the downstream Media3 GPU consumer has completed its read and returned the lease.
4. Close is rejected while a lease is outstanding. On close: flush/wait; remove every asset's entities; destroy every asset through AssetLoader; destroy ResourceLoader and AssetLoader; destroy material provider; then destroy View, RenderTarget, textures, Scene, Skybox, Renderer, Camera/light components, Engine, and imported GLES texture. Continue cleanup after an individual failure and preserve suppressed exceptions.
5. Do not create one Engine/Renderer/Scene/View/Camera/AssetLoader/ResourceLoader per actor, and do not wrap existing per-actor renderers in a shared facade.
6. The current 96 MiB GLB-source cap and 192 MiB conservative decoded-texture estimate remain preflight guards. They are not a complete GPU-memory measurement. The new renderer has one scene target, so target accounting must be changed to one colour+depth target; do not remove texture or model limits.
7. Keep the current SDR RGBA8 contract and continue rejecting HDR until an explicitly validated HDR pipeline exists.

## Integration sequence

### A. Extract a testable scene-frame plan

Use the existing `Studio3DAnimationExportPlan` and `StudioFilamentMultiActorFramePolicy` as the source of truth. Add a pure frame planner that:
- sorts actors by z-index then stable actor ID;
- rejects unknown animation actor IDs and duplicate samples for one actor;
- returns visible actor records and the animation sample for each at the same PTS;
- uses inclusive visibility start and exclusive visibility end;
- leaves actors with no animation sample in their default/rest pose;
- validates that the scene's actor IDs are unique.

Do not fork frame-rate or timeline logic already present in main.

### B. Implement shared session

Refactor the allocation and teardown code currently in `StudioFilamentOffscreenFrameRenderer` into one session owner. Avoid changing Media3 ownership until the session's one-output-frame contract and tests exist.

### C. Migrate export

Change `StudioFilamentMultiActorFrameRenderer` to become a compatibility adapter around the shared session, or remove it once all callers migrate. Change `StudioFilamentMovieGlShaderProgram` to draw the single scene texture once after the base video. Remove the per-actor texture loop. Keep one outstanding lease and the existing bounded Media3 output pool/back-pressure behavior.

### D. Migrate interactive preview

Replace the single-asset `ModelViewer` lifecycle in `StudioFilament3DPreview` with the same multi-asset session abstraction. Keep the Compose character selector as an editing target, but do not destroy/reload other actors when the selection changes. Use one preview clock and the same transform, animation, z-order, and visibility policies as export.

### E. Verify

- JVM tests: deterministic ordering, visible actor selection, visibility boundary behavior, unknown IDs, duplicate samples, default pose, transaction plan validation, and one-frame lease state machine.
- Android/native tests: two and seven distinct GLBs in one Scene, separate animation clocks, actor removal, failed second-asset load preserving the first, teardown ordering, and lease rejection.
- Pixel-level render checks: transparent edges, overlap ordering, alpha halos, camera framing, and preview/export parity.
- Export checks: A/V sync, exact PTS, bounded memory, no frame leaks, fast export, and valid MP4 metadata/playback.
- CI must run on the exact PR head before merge. No APK delivery and no physical-device claim; the owner performs physical-phone testing.

## Upstream research

- AssetLoader ownership and multi-asset Scene example: https://github.com/google/filament/blob/main/libs/gltfio/include/gltfio/AssetLoader.h
- FilamentAsset owns textures, vertex/index buffers and entities: https://github.com/google/filament/blob/main/libs/gltfio/include/gltfio/FilamentAsset.h
- Official sample with one Engine/Scene and independently animated instances: https://github.com/google/filament/blob/main/samples/gltf_instances.cpp
- gltfio overview and material / texture providers: https://github.com/google/filament/blob/main/libs/gltfio/README.md

## Explicitly not complete

This RFC does not implement the shared session, simultaneous preview, opacity/mask/blend controls, GPU memory measurement, or device/MP4 validation. Those remain engineering tasks and must not be reported as finished based on this document.
