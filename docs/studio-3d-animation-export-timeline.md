# Deterministic 3D animation export timeline

## Purpose and current integration

`Studio3DAnimationExportPlan` is the deterministic timebase shared by the movie scene loader and the Filament movie export effect. The current Media3 composition-level effect reads each composition frame's presentation timestamp, maps it to a bounded integer frame index, and samples the compiled plan for that frame. It then renders all loaded actors at that timestamp.

This is implemented and wired into the offline export coordinator when a `filamentScene` is present. It is not merely a future renderer contract. A physical-device MP4 acceptance test is still outstanding.

## Scheduling rules

- Supported frame rates are 24–60 fps.
- Movie duration is bounded to 30 minutes; at most 100 actor-animation tracks are accepted.
- A track has an inclusive start and exclusive end on the movie timeline.
- Animation playback speed is bounded to 0.05x–8x.
- Looping tracks wrap by the source animation duration; non-looping tracks stop at the final source time.
- Two tracks for the same actor may not overlap. Different actors may animate concurrently.
- Frame timestamps are computed from the integer frame index, not accumulated floating-point deltas. The final partial frame is retained by rounding frame count upward.
- `frameAt` calculates one frame on demand; it does not allocate a list for every frame of a long movie.
- The current remembered-scene loader selects each actor's chosen embedded animation and creates a looping track from movie time zero through the movie duration.

## Export frame flow

1. The scene loader validates each local GLB and reads its animation metadata.
2. It creates actor records with stable scene order and each actor's saved transform.
3. The export effect compiles the animation plan once when the Media3 GL shader program is configured.
4. For each incoming composition PTS, the effect computes the movie frame index and calls `frameAt`.
5. The multi-actor renderer applies each actor's active animation sample at the requested timestamp and renders all actors in z-order.
6. The effect composites the actor textures over the base video and releases the single outstanding frame lease after GPU reads complete.

## Validation boundary

JVM tests validate scheduling, loop/clamp behavior, playback speed, overlap rejection, frame-rate bounds and timestamp determinism. Android CI also validates compilation, manifest/lint diagnostics and APK creation. These checks do not prove visual correctness, real-device Filament behavior, audio synchronization or export performance.

The implementation is local and offline. It does not use AI, network asset loading or cloud rendering. The interactive editor preview now uses `StudioFilamentMultiActorPreviewSession` to load up to seven saved GLB actors into one shared ModelViewer Engine/Scene. Each actor keeps its own transform, visibility window and Animator; all actors advance from one shared preview clock and the scene is rendered once per display frame. Selecting an actor changes its editing controls without removing the other actors from the preview. This completes simultaneous multi-actor preview, but it does not by itself prove exact preview/export parity: the interactive preview and Media3 export still use separate rendering paths. Physical-device MP4 acceptance, visual framing/alpha/depth comparison and sustained-performance checks remain open (issue #413).
