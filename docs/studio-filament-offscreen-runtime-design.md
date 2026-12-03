# Studio Filament off-screen movie export runtime

## Implemented path in main

The current implementation is no longer only a future design. Main contains:

- A local GLB reader with a per-model maximum and an aggregate 96 MiB GLB source-data budget for the remembered multi-actor scene.
- GLB validation and animation metadata extraction before export.
- A remembered actor roster of up to seven actors, with per-actor scale, rotation, vertical offset and selected embedded animation.
- A scene loader that builds all remembered actors in deterministic z-order and creates their animation tracks.
- A Filament off-screen frame renderer and a multi-actor orchestrator. Each actor is rendered at the same requested movie timestamp; the returned actor textures are held under a single outstanding frame lease.
- A Media3 composition-level `StudioFilamentMovieGlEffect`. It creates the multi-actor renderer, schedules animation from composition presentation timestamps, draws the base video and then draws actor textures in z-order.
- Export-coordinator wiring. A scene disables fast-copy/transmux shortcuts that would bypass the 3D effect.

The path is local/offline and AI-free. The GLB source-data cap is not a decoded texture, total Filament heap, or GPU-memory cap.

## Frame and ownership contract

1. The scene loader reads only remembered local document URIs, subject to the per-file reader cap and the aggregate 96 MiB source-data cap.
2. The movie scene validates actor count, actor references and the deterministic animation plan.
3. Media3 supplies a composition frame and its presentation timestamp to the GL effect.
4. The effect maps the timestamp to the integer movie-frame clock and asks the multi-actor renderer to render every actor for that frame.
5. The renderer sorts actors by z-index and actor ID, renders them at the same timestamp, and returns one lease containing their GPU textures.
6. The effect draws the base video first, then the actor textures using premultiplied-alpha source-over blending.
7. The effect currently calls `glFinish()` before releasing the actor frame lease. This is conservative synchronization and bounded back-pressure, not a maximum-throughput implementation.
8. Actor renderers and GL resources are closed by the effect's release path. Renderer methods enforce their initializing GL thread and reject a new frame while a lease remains outstanding.

## Limits and compatibility

- The current movie overlay path is SDR RGBA8. HDR is rejected rather than silently clipped or tone-mapped.
- The composition supports up to seven 3D actors plus the base video layer.
- The renderer has a bounded per-frame lease and a separate target-memory policy. These do not account for every decoded GLB texture allocation or all driver/Filament overhead.
- The editor's interactive preview still uses a single `ModelViewer` for the selected actor. It does not yet show all saved actors simultaneously; that remains tracked by issue #413.
- The current scene loader gives every selected embedded animation a timeline track spanning the movie duration with looping enabled. Rich per-actor timeline editing remains future work.
- The GL effect is wired into the export composition, but passing CI is not proof of a successful animated 3D MP4 on a physical phone.

## Required acceptance testing

Before enabling this path as a generally reliable feature, test on physical Android 8+ devices, including lower-memory hardware:

- Render and export multiple actors together; inspect z-order, transforms, alpha edges and preview/export framing.
- Verify the output MP4 actually contains the 3D actors, has correct dimensions/duration and preserves source quality within the selected encoder profile.
- Measure audio/video synchronization and final presentation timestamps.
- Measure export wall time, output size, memory pressure, thermal throttling and sustained stability.
- Exercise cancellation, seek/flush, GL context loss, model-load failure and teardown; verify no frame lease or GPU resource is stranded.
- Test older/unsupported devices and confirm the explicit fallback/rejection behavior.

CI/JVM tests and APK builds are useful gates, but emulator skips and successful compilation do not replace these device tests.
