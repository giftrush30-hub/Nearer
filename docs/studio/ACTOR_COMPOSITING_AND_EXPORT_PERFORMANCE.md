# Studio actor compositing and export performance

Status: staged engineering work, not a claim of finished GPU rendering or device acceptance.

## 1. Independent character compositing

The shared Filament scene currently renders the roster into one RGBA8 texture. That is not enough to provide independent 2D editor-layer opacity, masks, and blend modes after actors have been merged into the same texture.

The next compositor contract uses:
- one Filament visibility bit per actor (layer 0 remains available for shared/global renderables);
- one light channel per actor, so embedded lights cannot unintentionally affect other actor passes;
- deterministic back-to-front ordering by z-index then actor ID;
- one reusable RGBA8 + depth actor target, one reusable RGBA8 backdrop-copy texture, and Media3's current output target;
- existing Studio GPU blend equations and mask rasterization as the CPU/GPU reference contract;
- explicit alpha conversion at the Filament-to-blend boundary and pixel fixtures on dark/light backgrounds.

StudioFilamentActorCompositingPlanner now validates the seven-actor ceiling, opacity, mask count, stable layer bits, light channels, and a conservative 16-byte-per-pixel target estimate. The 120 MiB target ceiling means 4K is rejected for this three-target pipeline; implementation must choose a smaller supported render size or a separately measured lower-memory path. Media3's own texture pool and driver allocations are additional and must be included before device acceptance. In addition, both multi-actor and shared-scene validation now inspect embedded GLB image dimensions before native loading, apply a full RGBA8 mip-chain allowance, and enforce a separate 192 MiB aggregate decoded-texture estimate across the actor roster. The estimate is deliberately conservative but does not account for every Filament, Media3 or driver allocation.

The isolated export render/composite loop is now wired: the shared Filament target renders each active actor using its visibility bit and light channel, then the GLES compositor immediately samples that texture before the next actor pass. It composites in deterministic back-to-front order and consumes the stored opacity, feathered ellipse mask and blend mode. Shared-scene validation now invokes the full 16-byte-per-pixel compositing planner before native target allocation, so the 120 MiB estimate is enforced at the actual output dimensions rather than merely tested in isolation. Each actor pass clears the colour target to transparent; the Filament View uses OPAQUE view composition to avoid the extra translucent-view intermediate path on a custom render target, while GLB transparent materials continue to use their material-level blending. At the compositor boundary, premultiplied Filament RGB is normalized to straight RGB before Studio's blend equations. The renderer captures and restores Media3's framebuffer binding around each Filament standalone pass before the compositor copies the backdrop. The CPU reference has explicit zero-coverage/zero-opacity and seven-mode regression tests. The interactive ModelViewer preview now attaches/detaches each character using the same normalized inclusive-start/exclusive-end visibility window as export, including legacy full-movie actors. The standalone ModelViewer setup viewport still does not run the appearance compositor. However, PR #499 now routes users from a selected movie's 3D setup screen to the movie-backed timeline preview, which attaches the same `StudioFilamentMovieGlEffect` composition path used by export. This gives users a practical place to inspect opacity, feathered masks and blend modes over the actual video; PR #500 ensures a fallback to the ordinary clip player is clearly disclosed. This is not yet proof of pixel-identical preview/export output: native GPU pixel parity, framebuffer orientation/alpha verification, actual video playback and device performance acceptance remain open.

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

## Media3 GL state ownership

The actor appearance pass now snapshots and restores the Media3 context's current program, active texture unit, 2D texture bindings on units 0 and 1, viewport, blend/depth/cull/scissor enable flags, and the two vertex-attribute enable flags it uses. Resource initialization also restores the active texture unit and unit-0 2D binding it temporarily changes. GLES2 does not provide a portable way here to restore the previous vertex-attribute pointer/client-buffer descriptors, so only their enable flags are restored; correctness depends on the following Media3 effect rebinding its own attributes before drawing. This is a remaining integration risk, not complete GL-state isolation. State hygiene is not proof of framebuffer orientation, alpha correctness, or visual parity; those still require captured native GPU pixel fixtures and device playback.

## Failed-initialization cleanup

The actor appearance compositor now treats GL setup as a transaction. If backdrop texture allocation, shader compilation, program linking, required attribute/uniform lookup, or the final GL error check fails, it deletes any program and backdrop texture created so far and resets its handles before rethrowing. Vertex and fragment shader objects are also deleted on both successful linking and fragment-stage compilation failure. This matters because a constructor that throws cannot be reached by the caller's normal `close()` cleanup path.

This is resource-lifecycle hardening, not proof that the shader renders correctly. Native GLES pixel fixtures and on-device export inspection are still required.


## Shared Filament setup and framebuffer failure paths

The shared-scene renderer now saves the active texture unit and that unit's 2D binding before allocating its imported RGBA8 output texture. It performs allocation on texture unit 0, restores the prior unit-0 binding, and restores the previously active unit. If allocation fails after creating the GL texture, it deletes that partial texture before propagating the error. Per-actor rendering also restores Media3's bound framebuffer in a `finally` block, including render/fence failures. These changes reduce cross-effect GL state leakage and partial-resource leaks; they do not replace native GL-state/pixel tests.


## Movie-backed preview route (PRs #499 and #500)

The selected movie's 3D setup screen now offers a direct route into its full timeline preview. That path uses the timeline composition player and attaches `StudioFilamentMovieGlEffect`, the same composition effect used during export. The standalone ModelViewer remains a character placement/movement setup viewport; it does not itself render the actor opacity, mask and blend-mode compositor. If the composition player cannot prepare or later fails, the timeline warns that its ordinary clip player does not show the saved 3D composition and preserves the scene/settings. This makes the full movie preview available for practical appearance review, but captured native GPU pixels and decoded MP4 comparisons are still needed before claiming visual parity.


## Final MP4 sample audit

After the final mux, NeaRer reopens the staged MP4 with Android `MediaExtractor`, requires exactly one video and one audio track, and walks the sample presentation timestamps in each track. Empty tracks, invalid timestamps, duplicate/out-of-order timestamps and unexpected track types prevent the staged file from being published. This confirms container parsing and demux sample continuity; it is not a codec decode, frame-visual, or A/V playback test.

## Native GLES fixture status

PR #505 adds an EGL ES2 pbuffer instrumentation fixture that executes the production actor appearance shader and compares pixel output against the CPU reference for all seven blend modes, premultiplied actor RGB over transparent output, and zero mask coverage. CI compiles the instrumentation Kotlin sources without assembling an APK. The fixture still needs execution on an Android runtime and representative physical devices before native pixel correctness can be claimed.
