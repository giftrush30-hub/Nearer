# Studio actor compositing and export performance

Status: staged engineering work, not a claim of finished GPU rendering or device acceptance.

## 1. Independent character compositing

The shared Filament scene currently renders the roster into one RGBA8 texture. That is not enough to provide independent 2D editor-layer opacity, masks, and blend modes after actors have been merged into the same texture.

The next compositor contract uses:
- one Filament visibility bit per actor (layer 0 remains available for shared/global renderables);
- one light channel per actor, so embedded lights cannot unintentionally affect other actor passes;
- deterministic back-to-front ordering by z-index then actor ID;
- one reusable RGBA8 + depth actor target and two reusable RGBA8 ping-pong blend targets;
- existing Studio GPU blend equations and mask rasterization as the CPU/GPU reference contract;
- explicit alpha conversion at the Filament-to-blend boundary and pixel fixtures on dark/light backgrounds.

StudioFilamentActorCompositingPlanner now validates the seven-actor ceiling, opacity, mask count, stable layer bits, light channels, and a conservative 16-byte-per-pixel target estimate. The 120 MiB target ceiling means 4K is rejected for this three-target pipeline; implementation must choose a smaller supported render size or a separately measured lower-memory path. Media3's own texture pool and driver allocations are additional and must be included before device acceptance.

The planner and pixel oracle are implemented and JVM-testable. The shared-scene renderer now assigns each actor its own Filament visibility bit and light channel, and includes embedded actor lights in the scene. Per-character opacity, normalized feathered-ellipse mask settings, and the existing seven blend-mode enum are now persisted in the local actor roster, validated/clamped on load and save, and carried into the movie actor model. This is storage/model plumbing only: the visible controls, isolated render/composite loop, mask upload, actual opacity/blend application, and preview/export parity are still pending. Do not describe these appearance controls as visually working in the 3D actor editor yet.

## 2. Preview/export parity

Preview and export must consume the same immutable actor appearance/transform/animation snapshot and the same composition timestamp. The export clock is driven by Media3 PTS; preview is driven by a pause-safe monotonic clock. Convert preview elapsed time to the same timeline PTS before sampling animation and visibility windows. Never reuse texture IDs or EGL resources across the separate ModelViewer and Media3 contexts.

Acceptance fixtures must cover same roster/order/transform/animation at identical PTS; animation and visibility start/end boundaries; actor add/replace/remove/reorder; dark/light backgrounds; transparent edges and all blend modes; resize/recreate; pause/resume; repeated setup/teardown; bounded frame leases and cancellation.

Pixel-level comparison remains required after native compositor integration. JVM policy tests do not establish visual parity.

## 3. Fast export without sacrificing quality

A single untouched MP4 may use the existing byte-for-byte copy path.

Multiple clips may use Media3 video transmux only when every source is a full-length normal-speed local video, clips are contiguous from timeline zero, there are no fades/transitions/effects, and all video track signatures match (codec/profile/level, dimensions, frame rate, rotation, colour metadata and codec initialization data).

Any failed probe or uncertain metadata must fall back to normal rendering; never lower resolution or bitrate silently. The final AAC/video mux copies encoded samples without recompression and preserves presentation timestamps. Progress callbacks are throttled to avoid dispatching one UI update per encoded sample.

The coordinator now enforces the full-length/contiguous timeline gate and probes each video track before enabling Media3 transmux. The safe fallback remains the regular render path.

## 4. Synchronization, performance and memory

Composition PTS is the video clock. Audio cue planning uses the same source trims, playback speed and timeline positions; AAC samples are generated against absolute 48 kHz frame positions. The final mux interleaves encoded samples by PTS and rejects duplicate/out-of-order timestamps within a track.

Keep one outstanding Filament frame lease, bounded Media3 output pools, and cancellation between long export stages. Measure wall-clock export duration, memory, thermal throttling, dropped preview frames and A/V drift on real low/mid/high devices. No performance numbers are asserted from JVM tests.

No APK, emulator smoke, physical-phone test or actual MP4 playback/visual check is part of this change. Those remain explicit acceptance tasks.
