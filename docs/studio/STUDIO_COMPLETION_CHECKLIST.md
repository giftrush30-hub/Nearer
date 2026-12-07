# NeaRer Studio completion checklist

This is the acceptance checklist for the complete offline-first Studio vision. It is intentionally broader than the current 3D-character/export pull request. A checklist item is not complete merely because a screen, button, placeholder, or JVM policy test exists: the feature must work end-to-end and pass its relevant acceptance checks.

## Product rules (apply to every Studio department)

- [ ] Works offline after the app and any optional asset packs are installed.
- [ ] No AI is used in the core movie editor or its rendering pipeline.
- [ ] No cloud rendering, mandatory account, or remote service is required.
- [ ] Beginner-first language: everyday labels, visible explanations, undo, safe defaults, and short lessons.
- [ ] Advanced controls are optional and do not block a first-time user.
- [ ] Preserve source media; never silently lower resolution, frame rate, bitrate, or quality to make export succeed.
- [ ] Save projects safely and recover after interruption, low storage, or app closure.
- [ ] Bound memory, storage, battery and thermal use; explain unsupported media clearly.
- [ ] Keep Android 8+ compatibility as the target where the required platform APIs and libraries permit it.
- [ ] Validate on representative low-, mid- and high-range physical Android devices before claiming device acceptance.

## A. Everyday movie editing

- [ ] Import video, photos, music, voice recordings and supported sound effects from the phone.
- [ ] Arrange multiple clips and tracks on a clear timeline.
- [ ] Trim, split, join, duplicate, delete, reorder, crop, rotate and resize clips.
- [x] Bounded timeline undo/redo, frame-snapped playhead, clip-boundary snapping, precise seek and source-frame-rate stepping (24–60 fps supported by the editor cadence resolver).
- [ ] Add titles, captions, subtitles, stickers, shapes and picture-in-picture.
- [x] Import extra local audio files as independent movie lanes; trim, split, reposition, set per-clip volume/mute, save locally, include them in the bounded undo/redo snapshots and mix all valid lanes into the offline export.
- [x] Synchronize up to eight simultaneous independent audio preview decoders to the movie playhead; export mixes every valid lane, not only the preview budget.
- [ ] Complete transitions, fades, speed changes and keyframe animation. Lossless freeze-frame capture as a still-image clip is implemented; remaining keyframe/advanced animation work stays open.
- [ ] Support complete project save, reopen, autosave and interruption recovery.
- [x] Flush the primary local timeline autosave before reporting it saved, and warn separately if the movie-list snapshot cannot be refreshed (PR #484, merged to main).
- [x] Detect missing local video, photo and music sources and let the user reconnect them without silently discarding edits (PR #473, merged to main).
- [x] Provide a simple first-project walkthrough covering clip order, preview, safe project saving, separate export and keeping original source files (PR #491, merged to main).
- [x] Add bounded 40-step undo/redo snapshots for the movie timeline, clips, music, colour/background effects, manual masks/shape-warp keyframes, captions, transitions, voice style and export quality; clip-indexed caption and warp timing are restored together (PR #507, merged to main).

## B. Visual design, colour and effects

- [ ] Exposure, brightness, contrast, saturation, temperature, tint and colour balance.
- [ ] Curves/LUT-style looks and a useful set of editable cinematic presets.
- [ ] Blur, sharpen, glow, vignette, grain, shadows and light effects.
- [ ] Blend modes, opacity, masks, feathering, layering and compositing.
- [ ] Green-screen/chroma-key and manual background replacement.
- [ ] Manual object isolation, tracking and keyframed masks where technically supported.
- [ ] Ready-made practical effects (for example smoke, sparks, rain, fire and lightning) with adjustable placement and timing.
- [ ] Validate alpha, orientation, edges, colour space and effects on light and dark backgrounds.

## C. 3D characters and scene tools

- [x] Local GLB character import foundations and bounded import validation.
- [x] Multi-character storage and scene/export foundations, up to the current seven-actor limit.
- [x] Character transforms, animation selection and per-character movie visibility windows.
- [ ] Beginner-friendly character placement, rotation, scale, depth and movement controls.
- [x] Build the movie export composition with the same Filament movie GL effect used by the full composition preview; compare scene fingerprints before export when the preview is active.
- [x] Per-character opacity, masks and blend modes are applied by the shared scene effect in both preview and export; native pixel fixtures are present, but have not been executed on a device.
- [ ] Multiple characters visible together with predictable depth, lighting and shadow behaviour.
- [ ] Simple camera, background, lighting and environment controls.
- [ ] Prepared character/prop/scene assets and a clear offline asset-pack management experience.
- [ ] Explain unsupported GLB content and memory limits before a long render begins.

## D. Voice, music and sound

- [ ] Record voice-over locally and select an external microphone when supported.
- [x] Import, trim, split, move, mute, adjust volume and mix multiple independent movie audio tracks; fade-in/fade-out and stereo-pan controls are available on each audio clip; pan is applied to export while the synchronized preview remains centred.
- [ ] Volume, fades, pan, noise reduction and practical EQ/compression controls.
- [ ] Pitch/key monitor and manual pitch correction with natural-sounding defaults.
- [ ] Voice polish and effects remain adjustable and do not overwrite source recordings.
- [ ] Sound-effect and music placement with clear licensing/source information.
- [ ] Timeline audio follows clip trims and speed changes correctly.
- [x] Check final MP4 track timestamps for A/V start/end drift and decode representative video frames plus an audio window before publishing.

## E. Export, saving and performance

- [x] Safe untouched-file copy path and guarded fast-transmux eligibility foundations.
- [x] Export progress updates are throttled.
- [ ] Export the supported MP4 profiles reliably, with audio/video timestamps preserved.
- [ ] Fast paths are selected only when source tracks are demonstrably compatible.
- [ ] Edited projects render effects at the intended quality; no silent quality reduction.
- [ ] Cancel safely, recover or clean temporary files, and report storage failures in plain language.
- [x] Capture export elapsed time, available memory and Android thermal status before/after export; show a warning when memory or thermal conditions are poor. Full sustained thermal/battery benchmarks remain open.
- [x] Verify real output files by decoding representative video frames and audio samples, not only by checking that export returned success.
- [ ] Verify orientation, frame rate, audio sync, alpha/composite appearance and clip boundaries on physical devices.

## F. Beginner Film School and creative workspace

- [ ] First-time guided project: import, arrange, edit, add sound, save and export.
- [ ] Short lessons for trimming, transitions, titles, colour, background removal and audio.
- [ ] 3D character lessons that explain choosing a file, moving a character and setting when it appears.
- [ ] Explain every advanced term in ordinary language and provide safe reset/undo.
- [x] Offline help and searchable lessons.
- [x] Illustrated Film School lessons, including save/resume guidance that explains why original source files must remain available.
- [ ] Starter templates and reusable project/asset presets that remain editable.

## G. Additional Studio workspace ideas from the broader brainstorm

These are separate capabilities and must not be represented as delivered by the movie editor itself:

- [ ] Graphics/design workspace with beginner-friendly creation and export tools.
- [ ] PDF and book reader integration with clear hand-off to NeaRer Library.
- [ ] Movie centre for organising locally stored finished videos.
- [ ] Clear sharing hand-off to NeaRer Share without duplicating its transfer engine.

The final MP4 muxer now reopens its completed output with Android `MediaExtractor`, requires exactly one video and one audio track, and walks each track's sample timestamps to catch empty or malformed post-mux timelines before publishing. This is container/demux validation only; it does not decode frames or replace real MP4 playback and A/V-sync inspection.


## Current verified implementation snapshot

The current main branch already contains foundational Filament multi-character work, including the GPU compositor foundation, multi-actor storage/export, actor selection, import-size and decoded-texture preflight protections, frame-rate handling, animation windows and character visibility windows. These are foundations, not proof that the full editor or all final visuals are complete.

PR #468's multi-character compositing/export integration is merged into main as `48d05f56b1194694a13fa905684c538672067d22`; the older PR #444 and preview-only PR #466 were closed as superseded. Main now includes isolated actor rendering and GLES composition for opacity, feathered masks and seven blend modes during export, plus live character-visibility preview and safer MP4 fast-copy/transmux handling. **The standalone ModelViewer setup viewport is not the final appearance preview.** PR #499 now routes a selected movie's 3D setup screen to the full timeline composition preview, which uses the same `StudioFilamentMovieGlEffect` as export; PR #500 warns when that path falls back to the ordinary clip player. This lets users inspect opacity, masks and blend modes over the real video in the movie-backed preview. Exact native pixel parity is still unverified. The standalone workspace character preview still uses a 30-minute guide clock when it is not tied to a specific movie project's duration. PR #505 adds real EGL/GLES2 pixel fixtures for all seven blend modes, premultiplied-alpha composition and zero-coverage masks; CI compiles the Android instrumentation source without building an APK, but the tests have not been executed on an Android runtime. MP4 playback, A/V drift, performance profiling and physical-device validation remain open.

PR #473's missing-media recovery is merged into main as `10a09cb4aa342c1120c3e30d682770b23eebb2cf`. The timeline checks saved video, photo and music document access, explains when a source is unavailable, and offers user-driven relinking. The selected replacement is not assumed to be identical to the original; the user is asked to review the resulting trim.

## Required release gates

1. **Automated correctness:** relevant JVM tests, Android manifest/build validation and database/offline regression checks pass on the exact final commit.
2. **Native rendering correctness:** pixel fixtures validate orientation, alpha, blend modes, masks, ordering and transparent edges on real GLES output.
3. **Actual movie correctness:** exported MP4s are decoded and played; clip boundaries, frame cadence and A/V sync are inspected.
4. **Performance:** export duration, peak memory, thermal throttling and cancellation are measured on representative devices.
5. **Device acceptance:** physical Android 8+ devices are tested, including a lower-memory device. Emulator checks alone do not satisfy this gate.
6. **Integration:** sync with main, review all changed files and merge only after the above applicable gates pass.

Do not claim the whole Studio is complete while any required release gate or core feature remains open. Do not claim a physical-device test, APK build, visual inspection or measured performance unless it actually happened.


PR #487's project-scoped 3D scene storage is merged into main as `4ebec34bbfd73da7c08df96abc08797b1ace900b`. Each saved movie now has its own local GLB actor roster and per-actor settings; preview and export scene loading use the selected movie ID. Duplicating a movie copies that movie's scene, while a newly-created movie does not inherit the standalone workspace scene. Exact-head Android JVM/manifest validation, diagnostic lint, SQLite/Robolectric and Word validation passed. The APK build/upload and emulator smoke steps were skipped; no physical-device test was performed. This closes cross-movie 3D scene isolation, not preview/export appearance parity.

PR #484's durable autosave change is merged into main as `ae005db7ffc20f5f9709736caabf40a866570cb5`. Timeline autosaves now use a confirmed local preferences write on the IO dispatcher before refreshing the movie-list snapshot. If the catalogue cannot be read or updated, the saved timeline is retained and the editor warns the user. This closes the durability gap in the primary autosave write, but does **not** complete the broader reopen/interruption-recovery acceptance item or physical-device validation.


PR #488's per-character appearance controls are merged into main as `df95a523db98bdbb29481b71a302eaa8d33a6410`. The selected character's own opacity, oval-mask position/size/softness and blend mode are loaded when switching actors; settings remain project-scoped. Exact-head Android JVM/manifest/lint, SQLite/Robolectric and Word validation passed, and there were no review threads. APK build/upload and emulator smoke were skipped; no physical-device test was performed. These controls configure export and are now viewable over the real video through the movie-backed timeline preview added in PR #499. The isolated ModelViewer setup viewport itself still does not reproduce those effects; native GPU pixel comparison between preview and export remains unchecked.


PR #490's offline Film School expansion is merged to main as `ab04f1b7294ac7b3f0c1d2719a3090590e6f02a1`. It adds illustrated lessons for character appearance, multi-character scenes and missing-media recovery, and updates the green-screen lesson to match the Advanced Tools path. Android JVM/manifest/lint, SQLite/Robolectric and Word checks passed; APK build and emulator smoke were skipped. No physical-device test was performed.


PR #500's 3D preview fallback warning is merged to main as `6e3fb346816611df75b59428bf96fbfcc312a1de`. If the composition preview cannot start or playback fails while a saved 3D scene exists, the timeline explicitly explains that the regular clip player does not show the 3D characters or appearance effects and that the saved scene/settings remain intact. Exact-head Android JVM/manifest and Word validation passed; APK build/upload and emulator smoke were skipped. No physical-device test was performed.

PR #499's movie-backed preview route is merged to main as `b33d491ea800e70a8f22052c198b01c6541c6767`. From a selected movie's 3D setup screen, users can open the movie timeline preview without losing the project or scene. This reuses the timeline composition path that attaches `StudioFilamentMovieGlEffect`, also used by export, so the movie-backed preview is the place to inspect actor opacity, masks and blend modes over the real video. The isolated ModelViewer setup viewport remains a setup tool and is not pixel-identical. Exact-head Android JVM/manifest and Word validation passed; APK build/upload and emulator smoke were skipped. No physical-device test was performed.


## Independent movie audio lanes

The movie timeline imports additional local audio files as separate lanes and stores them in each movie's multi-track project. Each clip supports move, source trim, split, mute, volume and fade-in/fade-out controls. The synchronized preview applies the same fade envelope as the offline PCM mix used for final MP4 export. Up to eight extra clips can be monitored simultaneously in preview; export is not limited by that preview cap. The legacy background music bed remains separate to avoid double-mixing. Timeline preview stereo pan parity and physical-device listening/A/V acceptance remain open. The feature is offline-only and uses Android local media decoding.


## Freeze-frame capture

The movie timeline can capture a lossless PNG still from a selected video clip at the current movie playhead when that playhead is on the clip; otherwise it uses the clip midpoint. The still is appended as a separate freeze-frame image clip with a three-second default duration that can be extended up to 30 seconds, and is excluded from the global gentle-photo-motion effect so it remains truly still. Capture runs off the UI thread, bounds decoded bitmap memory, writes to a temporary file and atomically publishes the PNG into app-private storage. The versioned project codec preserves the freeze-frame type while older project versions default to ordinary photos. Playhead-to-source mapping accounts for clip trims, playback speed and crossfade overlap. Actual codec compatibility, appearance and export quality still require physical-phone validation.

## PR #510 six-part movie-editor completion batch (merged to main)

PR #510 is merged into main as `1520d7ccbe31788dd766ced4dbf251965c21164b`. It integrates independent movie-audio clip trim/split/move controls, per-clip gain and mute, bounded synchronized preview players, source-frame-rate playhead navigation with clip-boundary snapping, and a shared 3D scene effect in both preview and final export. A scene fingerprint gate detects differences between the active preview scene and the export scene.

The final MP4 publication path checks video/audio sample timestamps for start/end drift, decodes representative picture frames at the beginning/middle/end, and decodes a bounded audio window before the file is published. Export diagnostics record elapsed time, available memory and (Android 10/API 29+) thermal status; severe heat or low memory is reported in the completion message. These checks are not a sustained benchmark and do not measure battery drain or peak GPU/driver allocation.

Studio JVM, Android manifest/build validation, Library SQLite/Robolectric and Word checks passed for the merged batch. Emulator smoke and APK build/upload were skipped. Android instrumentation sources are compiled by standard validation, but EGL/GLES pixel fixtures (including feathered-mask edge coverage) have not been executed on an Android runtime. Native rendering appearance, physical-device export, sustained thermal/battery profiling and low-end Android 8 device acceptance remain reserved for physical-device testing.
