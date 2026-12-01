# NeaRer Studio — product and engineering contract

Status: product direction agreed on 24 November 2026. This document separates the agreed vision from features already implemented.

## Product promise

NeaRer Studio should feel like a simple movie-making studio on a phone, not like a desktop 3D game editor squeezed onto a small screen.

**Simple on the outside. Powerful on the inside.**

A first-time user should be able to make a short movie using plain-language actions and ready-made resources. Advanced controls remain available but are never required for ordinary tasks.

## Non-negotiable rules

1. **No AI.** No AI model, cloud inference, AI editing service, or AI-only feature may be required by Studio. Character, effects, tracking, cutouts, animation and transformations must use conventional graphics, signal processing, compositing and manual controls.
2. **Offline-first core.** Importing local media, editing, project saving, lessons, effects included with the app, previewing and exporting must work without an internet connection. Network access may be used only for an explicitly optional paid service or feature, never as a hidden requirement.
3. **Beginner language.** Use words such as “Add video”, “Cut”, “Join”, “Move”, “Add music”, “Put words on screen” and “Make video”. Explain technical controls only when the user opens advanced tools.
4. **Ready-made first.** Prefer ready-made characters, movement clips, environments, effects and scene templates. Do not make users model, rig, script or build a game-like scene just to make a movie.
5. **Fast, safe project saving.** Save small project changes locally and often. Saving an edit must not trigger a full video export. Preserve original media and recover project state after an interrupted session.
   - If an individual project or the project catalogue is corrupt, blank, or uses a newer unsupported format, preserve the original bytes, show a read-only recovery message, and block catalogue mutations. Never autosave an empty/default replacement over saved data.
6. **Protect the rest of NeaRer.** Studio must be isolated from Messaging and HyperTransfer failures, loaded only when opened, and must not keep large render buffers or 3D assets resident when it is closed.
7. **Be honest about device limits.** Check memory, graphics and codec support. Offer lower-cost previews and export settings. Do not promise a resolution or effect that the phone cannot process.

## Agreed Studio departments

- Movie Editor: trim, split, join, reorder, crop, speed, titles, captions, transitions and colour adjustments.
- Visual Effects: compositing, HD chroma-key background replacement, manual masks/rotoscoping, particles, fire, lightning, smoke, water, explosions, glow and other conventional effects. Body/appearance transformations should use explicit manual masks, mesh warps and keyframes; do not imply automatic person recognition or AI cut-outs.
- Character Workshop: ready-made people, animals and creatures, plus optional character appearance controls.
- Movie World Workshop: ready-made locations and a simple way to arrange or customize sets.
- 3D Movie Studio: complete 3D scenes with characters, animation, virtual cameras, lights, environments and sound.
- Sound Studio: voice recording, sound effects, music, mixing and conventional voice processing, including pitch, formant, timing, equalization, reverb and ready-made radio/robot/character-style presets where the processing can be rendered offline.
- Scene Director: guided, template-based scene assembly with plain-language steps.
- NeaRer Film School: short offline lessons and practice tasks built into Studio.

The 3D system should support realistic and stylized looks. Motion capture may be an optional advanced input; ready-made animation clips are the default because they are simpler and faster.

## Technical direction to validate

- Keep the existing Android/Compose application shell and current Media3-based video/audio capabilities.
- Keep video decoding and export on Android media APIs where they meet the need; do not add a large dependency without measuring its APK, memory and performance cost.
- Build effects as bounded, reusable processing stages. Prefer GPU rendering for live previews when supported, with a lower-cost fallback.
- Treat 3D as a separately loaded engine/runtime with optional asset packs. Do not load the 3D engine or large asset libraries on the app home screen.
- Store project instructions and references to source media, not duplicate copies of every source video. Use a versioned project format and safe local writes.
- Generate preview-quality frames or proxy media only when needed; release temporary files and graphics resources when a project closes.
- Use device capability checks and conservative defaults before enabling expensive effects or export settings.
- Keep Film School text and illustrations bundled locally. Do not embed large tutorial videos in the base APK.

## Delivery order

### Foundation — current work
- Make the Studio home screen easier for beginners to understand.
- Add an offline Film School with short lessons and local progress.
- Preserve and build on the existing video timeline, editor, audio tools and project codecs.

### Next: dependable movie projects
- Multiple named projects rather than one shared timeline.
- Safe autosave and recovery after process death.
- Clear project list, duplicate/rename/delete and media-missing recovery.
- More complete clip-level controls and predictable preview/export behaviour.

### Next: beginner editing workflow
- Guided first-movie flow.
- Simple clip ordering and trimming.
- Music, titles, captions and transitions with plain-language controls.
- Helpful export quality choices based on the phone.

### Next: visual effects
- Layered composition, chroma key, manual masks/rotoscoping, motion tracking and reusable effect presets.
- Build and test each effect as a real offline feature; verify the same result in preview and the exported file. Include ready-made cinematic/action-style presets only when the final render contains the effect; never present a decorative mockup as a working effect.

### Next: ready-made 3D filmmaking
- Separate 3D engine evaluation and Android device benchmark.
- Small starter library of optimized, rigged characters, animation clips, sets, cameras and lights.
- Scene templates that can be changed without game-development knowledge.
- Optional packs and memory-aware loading.
- Only after the engine and export pipeline pass real-device tests should the full 3D workflow be advertised.

## Movie editor implementation audit — 1 December 2026

This is a source-code inspection, not a claim of successful device testing.

### Present in the current code (source audit, 1 December 2026)
- Named local movie projects, versioned local timeline data, project creation, duplication, rename and delete.
- Up to 12 ordered clips, video trimming, split-in-half, still-photo clips (five-second default), and per-clip playback speed from 0.25× to 4×.
- Persistent project settings for colour grade, titles, timed captions, transitions, chroma key, particle effects, manual subject masks, multi-point mesh warp and export quality.
- Local preview plus a separate offline export path using Media3 Transformer, disk-backed PCM audio mixing, AAC encoding and MP4 remuxing.
- Original clip audio plus an optional looping music bed and mute control; image clips are excluded from source-audio mixing.
- Optional offline voice-polish presets applied only to original video audio before mixing; background music remains unchanged and movie project settings are copied/deleted with the project.
- Brightness, contrast and saturation; green/blue chroma key with edge softness and spill controls; image/video replacement backgrounds.
- Static titles, timed caption layers, clean cuts, fade-through-black and an application-managed overlapping crossfade sequence with matching audio fade envelopes.
- Manual oval subject masking and up to eight manually positioned mesh-warp control points. These are not automatic person segmentation or face/body detection.
- Ready-made fire, smoke, explosion, sparks and lightning particle presets.
- Offline Film School with seven short lessons and locally stored lesson progress.
- Safe temporary export publication, MP4/container and media-metadata checks, output-duration/resolution checks, cancellation cleanup, and fast-copy / eligible MP4 transmux paths.

### Remaining acceptance work before calling the movie editor complete
- Physical-phone verification of preview/export parity for crossfades, chroma key, masks, mesh warp, particle effects, still images, clip speed and audio synchronization. Automated tests and a successful APK build do not replace this.
- Add still-photo pan/zoom motion presets and additional beginner-friendly transitions beyond cut, fade-through-black and the current crossfade.
- Expand and verify ready-made cinematic/action effects; only advertise effects that are present in the rendered MP4, not merely a preview or a planner.
- Improve manual freeform body/appearance workflows (polygon masks, keyframed mask/warp editing and practical tracking controls). Keep manual operation explicit; no AI cut-outs or automatic person recognition.
- Movie export now offers optional offline vocal-polish profiles on original video audio (Clean Studio, Warm Condenser, Bright Pop, Podcast Voice, Clean Narration and Lead Vocal). Processing uses bounded disk-backed PCM before mixing, leaves background music and source media unchanged, and is included in the final AAC mix. Listening acceptance across real recordings and physical devices remains; this is not pitch correction or spectral denoising.
- Verify device-aware export choices and fallbacks on low-memory Android 8-class hardware: output dimensions, codec compatibility, frame pacing, peak memory, sustained export speed, storage requirements and thermal throttling.
- Test process-death recovery, revoked/missing source-media permissions, interrupted exports, low-storage failure and project duplication/deletion on physical devices.
- A true general-purpose multi-input GPU compositor for non-source-over blend modes and arbitrary independent visual layers is not yet wired into the movie export path. Do not expose Multiply/Screen/Overlay etc. as working movie-export features until a MediaCodec/EGL render path is implemented and validated.

Do not mark a capability complete solely because a button, model, planner or preview exists. The acceptance gate is a successful exported result plus relevant automated tests and, for device-sensitive behaviour, physical Android testing.

## Acceptance checks for every Studio feature

- Works with airplane mode enabled, unless the feature is explicitly marked as an optional online service.
- Adds no AI dependency.
- Uses plain-language labels and has a beginner path.
- Does not modify source media unless the user explicitly chooses to overwrite it.
- Saves project settings without starting a full export.
- Handles missing files, denied permissions, low storage and process recreation safely.
- Has unit tests for codecs and editing rules, plus device tests for playback, GPU use, memory, heat and export. Verify exported resolution, frame pacing, audio/video sync and effect parity; do not claim HD output until checked on supported devices.
- Does not block or destabilize messaging, nearby connections or file transfer.


## Movie editor completion batch — 2026-12-01

The offline movie editor must remain beginner-first, preserve source media, and never require AI, cloud processing, or network access.

Current implementation in the active movie-editor completion PR:
- Still-photo timeline items use a default five-second duration and are persisted with a versioned project format. Legacy v1/v2 projects remain readable.
- Per-clip speed is constrained to 0.25x–4x. Preview/export video timing and PCM source-audio sampling use the same playback rate; timeline duration, captions and later clips must use the shortened/expanded duration.
- Ready-made looks are combinations of existing offline colour and particle effects. They must affect both preview and the exported result.
- Manual oval masking provides adjustable centre, width, height and feather, plus scale/rotation of the masked subject. It is manual masking, not AI segmentation or automatic body detection. Use with a replacement background.
- Export choices are Original, 480p, 720p and 1080p. Requested encoder bitrates are presets, not guaranteed device performance or quality measurements.
- Fast-save path: one untouched, full-length MP4 at Original quality is copied unchanged on an IO dispatcher and validated before publishing.
- Multi-clip fast-join path: only untouched, full-length MP4 clips with matching, probed AVC/HEVC video sample formats may be joined by video transmuxing. Unknown or incompatible formats must fall back to normal rendering.
- Single-clip trim path: use Media3's partial-transmux trim optimization only for eligible unedited MP4 clips; it may fall back to full rendering when the encoder cannot stitch compatible samples.
- A crossfade timing/opacity planner exists, but true overlapping crossfades are not exposed until a dedicated multi-input compositor/export path is implemented and verified. Media3 Composition currently documents crossfading video/audio tracks as unsupported.
- Remaining work: real multi-input crossfade rendering, freeform/mesh body warps beyond the oval-mask transform, device-capability-aware quality fallback, export performance benchmarks, and physical-device validation.

Fast-save guarantee: do not claim that edited movies can always be saved instantly. Any edit requiring decoding, compositing, effects, speed changes, audio mixing, or resolution changes still needs rendering. Prefer safe sample-copy/transmux paths when compatibility is proven, and otherwise use hardware-assisted rendering with progress and cancellation.


## Rendering and device-safety follow-up — 2026-12-01

The active rendering integration branch adds the following implementation, pending exact-head CI and device verification:

- Real overlapping crossfade timing is represented as separate video-only Media3 sequences with explicit leading gaps. The overlap is aligned to the selected frame rate and capped to half of each adjacent clip so three clips do not occupy the same transition window.
- A time-dependent `VideoCompositorSettings` alpha ramp blends the outgoing and incoming video inputs. Media3 overlays the first registered input on top, so the upper outgoing input fades down while the lower incoming input remains opaque; this avoids double-alpha darkening. The offline PCM audio planner receives the same clip start times and fade-in/fade-out envelopes, so picture and source audio share the shortened crossfade timeline.
- The Media3 documentation still lists crossfading tracks as an unsupported built-in Composition operation. This implementation is an application-managed source-over alpha transition using separate sequences and the compositor settings callback; it must remain behind the Studio transition control until exact-device playback and export parity are verified.
- A manual GPU shape-warp effect uses up to eight validated local displacement pins. The first editor control exposes one pin with manual position, horizontal/vertical displacement and influence radius. It does not detect bodies or faces, and it does not claim automatic segmentation or tracking. The effect is used by the same preview/export video-effect chain and stores its controls locally.
- Export preflight probes the device's local H.264 encoder size/rate capabilities, available RAM, free storage and Android thermal status. It recommends a lower supported size rather than silently changing a requested resolution; memory/storage/thermal pressure is surfaced as a warning.
- The PCM master remains disk-backed and bounded-block mixed; exports remain cancellable and temporary intermediates are cleaned on completion/failure. Fast-copy/transmux paths are only eligible when the edit would not be lost.

Research references:
- Android Media3 Composition guide: https://developer.android.com/media/media3/transformer/composition
- Media3 VideoCompositorSettings API: https://developer.android.com/reference/kotlin/androidx/media3/common/VideoCompositorSettings
- Media3 DefaultVideoCompositor stacking order: https://developer.android.com/reference/kotlin/androidx/media3/effect/DefaultVideoCompositor
- Media3 sequence gaps: https://developer.android.com/reference/androidx/media3/transformer/EditedMediaItemSequence.Builder
- Android MediaCodec capability guidance: https://developer.android.com/reference/android/media/MediaCodec

Acceptance boundary: automated planner tests and a successful APK build are necessary but not sufficient. Verify crossfade alpha timing, audio sync, shader compilation, exported MP4 dimensions/duration, frame pacing, memory/heat and cancellation on physical Android devices before marking these features complete.
