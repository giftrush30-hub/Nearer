# NeaRer Studio — professional editor workspace redesign

Date: 7 December 2026
Status: implementation batch in progress; not a claim of complete redesign or device validation.

## Product decision

Rebuild the editing experience around a professional, preview-first workspace inspired by the usability lessons of CapCut and VN, with NeaRer's own navy-and-gold identity. Do not copy their branding or exact screens.

The core rule is: the media being edited must own the screen. Tools are secondary, contextual and organised into compact panels. No editing destination should be a long page of unrelated cards.

## Non-negotiable constraints

- Offline-first. No AI, cloud rendering, account requirement or online dependency for core editing.
- Preserve the existing local project formats, media references, editing engines, export paths and recovery behaviour unless a separately tested migration is provided.
- Never delete or overwrite original source media when saving an edit.
- No silent reduction of source quality to force an export.
- No APK build or physical-device claim as part of this source batch.
- Beginner wording first; advanced controls remain available but are grouped and explained.
- Design for narrow Android phones, system font scaling, portrait and landscape, touch targets and keyboard/system insets.
- Every visible control must work and report busy, success and failure states honestly.

## Shared editing shell

Every editor should use the same visual grammar:

1. Compact top bar: Back, project/media name, Undo, Redo, Save/Export.
2. Dominant canvas: video/photo preview or audio waveform/arrangement.
3. Playback/position row where relevant: play/pause, current time, total time, frame/position controls.
4. Main editing surface: timeline or adjustment panel.
5. Contextual tool strip: changes when the selected clip, layer, text, image or audio track changes.
6. Advanced controls are optional and collapsible; do not mix them into the beginner's first view.

Use the available screen height deliberately. Avoid putting the preview and the full tool catalogue into the same vertically scrolling column. If controls need more room, scroll the control panel independently while keeping the preview visible.

## Movie Studio

### Default view
- Large preview with stable aspect ratio and fit-to-screen behaviour.
- Clear play/pause, time readout and undo/redo.
- A visible clip strip/timeline with horizontal scrolling and pinch/step zoom.
- Primary actions: Add video/photo, Trim, Split, Text, Music, Save movie.
- Track labels use plain words: Video, Photos, Words, Music, Voice and Effects.
- Selection changes the bottom tool panel to the selected item's actions.
- Landscape mode may allocate more width to the timeline; portrait remains usable.

### Advanced view
- Multi-track precision timeline, layer ordering, keyframes, masks, colour controls, motion tracking and supported compositing.
- Advanced controls must not crowd the default workspace.
- Unsupported preview/export parity must be disclosed before export.

## Photo Studio

- Photo preview occupies the largest available region and is never squeezed into a thumbnail-sized area.
- Preserve the source aspect ratio using fit-inside by default; allow pinch zoom and a clear fit/reset action.
- Keep quick looks compact.
- Put Light, Colour, Crop, Detail and Effects in a scrollable lower tool panel that does not take preview space away unnecessarily.
- Make before/after comparison, reset, save edited copy and share easy to find.
- Use a separate copy for export and clearly say the original remains unchanged.
- For small phones, cap the controls panel height and scroll the controls internally, not the whole editor.

## Audio Studio

- Show a prominent waveform/arrangement timeline, time ruler and playhead.
- Each track has a readable name, waveform, mute/solo and level controls.
- Track selection opens contextual trim, fade, volume, left/right position and optional effects.
- Keep recording/import, play/pause and final mix export visible.
- Equaliser, reverb, beat grid and tempo automation live under clearly explained advanced controls.
- Distinguish live preview behaviour from export-only processing.

## Studio home

- A compact, balanced destination chooser for Movie, Audio and Photo, with Graphics clearly marked Coming Soon.
- Do not turn the home into a long catalogue of repeated descriptive cards.
- Recent projects and local media are accessible without burying the three primary destinations.
- Film School and 3D remain discoverable as secondary destinations.

## First implementation in this batch

The first implementation batch now includes:

- Studio home: compact two-column launch grid for Movie, Audio, Photo and Graphics (Coming Soon), replacing large stacked destination cards.
- Movie Studio: move the existing Media3 preview and playhead to the top, enlarge the preview, and add a horizontally scrollable clip strip. Tapping a clip seeks to its timeline start; existing reorder, trim and effect controls remain intact.
- Photo Studio: allocate more height to the image preview and constrain adjustments to a capped, independently scrollable panel.
- Audio Studio: tighten the workspace and draw separate arrangement lanes for each sound, including start position, duration and muted state. This is an arrangement view, not a fabricated audio waveform.

These are substantial structural improvements, but not the finished redesign. The remaining work is to turn the long Movie/Audio control catalogues into compact contextual tool panels and keep the main preview/timeline visible together across phone sizes.

## Acceptance gates

### Automated/source validation
- Kotlin compilation and existing Studio unit tests pass on the exact PR head.
- No project codec, media permission, autosave, export or file-provider regressions.
- Photo preview and control layout modifiers compile and do not create unbounded measurement.
- No Studio screen introduces network or AI dependencies.

### Visual/device validation
- Review at narrow phone widths and large system text.
- Confirm preview is meaningfully large in portrait and landscape.
- Confirm controls remain reachable without covering or collapsing the preview.
- Test with large and small photos, high-resolution images, revoked URI permission and export failure.
- Test video timeline gestures and playback on physical Android devices before calling the editor visually complete.

### Integration
- Audit all open Studio pull requests and Studio-named branches.
- Compare each branch against current main; do not merge stale or duplicate branches blindly.
- Reuse validated work only after checking its diff, CI and compatibility with the current project model.
- Keep this redesign in a dedicated branch and open a reviewable PR; do not push directly to main.


## Follow-up correction — preview-first ordering

- Moved the actual Media3 movie preview above the playhead ruler, seek slider, and frame-step controls. The preview is now the first substantive editing surface after the compact Studio header, rather than showing navigation controls before the image.
- Kept the timeline navigation and manual mask overlay attached to the same preview/player state; no media source, edit state, or export behavior was intentionally changed.
- Latest commit: `889423c8c092d0b6c38199509d51e2eb54d6ed8b`. GitHub checks have been created for this commit; at the time of this note the non-emulator checks are queued, and emulator smoke is skipped. No APK or physical-device test was performed.


## Major Movie Studio workspace pass

- Replaced the single uninterrupted Movie Studio control catalogue with five focused tool sections: **Clips, Audio, Text, Effects and Export**. The section selector is horizontally scrollable for narrow phones and preserves the selected section while the project remains open.
- Kept the existing project state and editing actions in their original controls; this is a presentation/organisation change, not a replacement editing engine. Clip arrangement and trim actions remain in Clips; independent audio lanes, music and recorded-sound polish remain in Audio; title and timed caption controls remain in Text; colour, keying, masking, mesh warp, motion tracking, transitions, particles and 3D status remain in Effects; quality, export progress, cancellation and sharing remain in Export.
- The selected section defaults to Clips so a first-time editor lands on the most common workflow. The persistent preview and clip strip remain above the section selector in the current layout.

## Older Studio branch audit — 2026-12-07

- Audited PR #509 (independent movie audio lanes). Its original adapter/test and export wiring are already represented on current main, with later hardening such as duration bounds, fades and stereo pan. No wholesale cherry-pick is needed.
- The substantive Movie Studio capabilities from PRs #510, #519, #523 and #527 are already merged to main (timeline/export completion, fades/pan, freeze-frame capture and independent audio-lane export coverage).
- PR #535 is 55 commits behind current main and diverged. Its Movie Studio differences are plain-language labels and guidance already substantially represented by current main or this redesign; it does not contain a missing movie-editing engine feature to merge. Its audio/Film School/3D design refinements should be considered separately and selectively, not merged wholesale.
- PR #532 is also stale/diverged and removes Scanner sources; it must not be merged as-is. Its small Studio presentation changes are superseded.
- Closed, unmerged Studio design branches #520, #528, #529 and #530 are stale variants of earlier home/editor wording and layout work. The current mainline and this active workspace redesign supersede them; no feature-bearing Movie Studio implementation was found that should be copied blindly.

## Validation status for the tabbed workspace

- Latest tabbed-workspace commit: pending CI result. The tabs are Compose UI state only and do not alter the saved movie project format.
- No APK build, emulator claim, or physical-device validation is made. The editor still needs visual review at narrow phone sizes, larger font settings, and with long project names / many tracks.


## Selected-clip workflow follow-up — 2026-12-08

- Added selected-clip state to the visible timeline strip. Selecting a clip seeks to its start and opens its contextual editing actions in the Clips section.
- The contextual panel exposes move left/right, duplicate, split-in-half and remove actions. These operations reuse the existing caption-layer and mesh-warp keyframe remapping helpers so related overlays/keyframes follow the clip operation.
- Newly imported video and photo clips become the active selection. The selected clip is identified in the contextual panel by its name and duration.
- Corrected the selected-clip label so the displayed clip number is evaluated rather than printed as literal template text.
- The latest Android validation workflow's APK build and upload steps were skipped; no installable APK artifact was produced by that run. No physical-device validation has been performed.
- Commit: `23a40336dee1d4225ee96c0543a1c5ebf1c9f5fa`. CI for this exact commit is not yet visible in the workflow-run listing at the time of this update.
- Current `main` has two Share commits beyond the redesign branch's merge base. They are unrelated to Studio and have not been copied into this branch. PR #581 remains open and unmerged; revalidate after the base advances.
