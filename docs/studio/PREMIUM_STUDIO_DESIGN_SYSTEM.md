# NeaRer Studio — premium, friendly design system

This is the shared visual and interaction contract for Movie Studio, Audio Studio and Photo Studio. Graphics Studio remains a clearly marked Coming Soon destination until a real editor is approved and built.

## Product feeling

Studio should feel like a calm, capable creative room: premium without looking expensive or intimidating, lively without distracting motion, and powerful without forcing beginners through professional terminology.

- Keep NeaRer's existing navy and gold identity, original logo and clean Android typography.
- Use gold for important creative actions and selected emphasis, mint for safe/on-device status, warm white for primary text and muted text for explanations.
- Do not turn every surface blue. Keep the page background deep navy and use restrained, slightly lighter panels to group related tools.
- Use consistent rounded cards, comfortable spacing and readable text. Avoid tiny all-caps labels as the only explanation of a control.
- Keep the interface vertically usable on narrow phones. No dense desktop-style multi-column panels.

## Shared hierarchy

1. Workspace name and a short, human welcome.
2. One sentence explaining what the workspace does.
3. The main working area or preview.
4. Common actions in plain language.
5. Related controls grouped into clear panels.
6. Advanced controls behind an explicit expand/collapse action.
7. A clear save/export finish action with an honest progress and result state.

## Language rules

Prefer:
- “Add videos”, “Add photos”, “Add audio”
- “Save finished movie”, “Save edited photo”, “Save finished mix”
- “Brightness”, “Colour strength”, “Warmth”
- “Replace the background”, “Titles and captions”
- “Your work stays on this phone”

Avoid unexplained terms in the beginner path:
- “Render”, “transmux”, “chroma key”, “particle”, “multi-track”, “BPM”, “EQ”, “gain”, “pan”, “keyframe”

Technical controls may retain accurate terminology where needed, but pair it with a plain explanation. Never hide important limitations or imply that a preview includes an effect when it does not.

## Destination-specific design

### Movie Studio
- Make the first steps obvious: add media, arrange clips, preview, add sound, save.
- Keep the preview and clip sequence visually dominant.
- Put advanced picture manipulation, background replacement, shape warping, timed captions, transitions and effects in clearly named optional groups.
- Keep original media safe and explain that exports are separate files.
- Explain preview limitations and unsupported effects before export, not after.

### Audio Studio
- Keep this a separate destination from audio tracks inside Movie Studio.
- Make recording/import, listening, arrangement and final mix the obvious path.
- Explain that a layer is one sound or recording; show the selected layer clearly.
- Put beat timing, equaliser, stereo position, reverb and tempo automation behind clear explanations so new users are not overwhelmed.
- Make it obvious when a control affects final export but is not represented in the live preview.

### Photo Studio
- Keep the photo preview central and preserve the original image.
- Use readable quick looks and plain-language light/colour controls.
- Make reset, save a copy and share clear, distinct actions.
- Never imply the original is overwritten when the editor creates a separate export.

### Graphics Studio
- Informational, non-interactive Coming Soon card only. Do not create a fake editor or imply the design tools are ready.

## Interaction and accessibility

- Aim for 48dp minimum height for primary touch actions; use larger targets for frequently used timeline controls.
- Labels must remain readable at normal Android font scaling.
- Controls need visible selected, disabled, busy and error states.
- Destructive actions require confirmation and explain what is deleted; never imply source media is deleted when only a project reference is removed.
- Every visible action must work. Avoid decorative controls that look tappable.
- Preserve undo/reset where available and use plain-language feedback.
- Avoid motion that blocks input or causes long loading. Keep progress informative and allow safe cancellation where supported.

## Offline and quality promises

- Core workflows stay local and usable without a network.
- No AI is introduced into Studio's movie, audio or photo editing.
- Do not silently reduce resolution, frame rate, bitrate or source quality to force an export.
- Preserve source files; edited outputs are separate copies.
- Be honest about device capability, unsupported formats, preview/export differences, storage limits and unverified physical-device behaviour.

## Acceptance checklist for each workspace

- A first-time user can identify the next action without asking for help.
- The main action is visually clear and not buried among advanced controls.
- All visible labels are understandable at normal phone width.
- The workspace remains readable on a narrow Android screen and with larger system text.
- Controls have adequate touch targets and clear state feedback.
- Saving/exporting explains what is being saved and where it goes.
- Existing projects, routes, local files and editor features remain intact.
- Exact-head Studio JVM and Android validation pass.
- Physical-device review is still required before claiming final visual or performance acceptance.

## Current design pass

The coordinated Studio design batch updates the home welcome and destination labels, Movie Studio introduction and optional-tool headings, Audio Studio welcome and project controls, and Photo Studio labels and save actions. This is a first shared-language and hierarchy pass, not a claim that every screen has received a complete visual redesign. Timeline density, control touch-target review, full preview/toolbar composition, Film School and 3D setup still need dedicated design and physical-device acceptance.


## Second design batch — working-screen composition

The next design pass makes the editor screens feel like guided creative workspaces rather than long lists of settings.

### Movie Studio
- Introduce a four-part beginner path: add media, arrange clips, preview, save.
- Make the preview/playhead language describe the action in everyday terms.
- Name the clip area as the place to arrange clips, not merely a technical timeline.
- Keep the actual clip sequence, preview, trim controls, sound lanes and optional advanced tools available; the guide is explanatory and does not lock users into a wizard.
- Keep all source-preservation and export-quality promises visible.

### Audio Studio
- Introduce a four-part path: add sound, arrange, mix, save.
- Explain that each layer is one recording, instrument or sound.
- Use friendly names for tone shaping while retaining exact technical values where they matter.
- Keep beat alignment and detailed mixing controls available without making them the first thing a beginner must understand.
- Continue to disclose which processing is applied during export versus live source preview.

### Photo Studio
- Put a short, friendly instruction directly beside the photo identity and preview.
- Make quick looks feel like starting points, not one-tap irreversible filters.
- Keep light and colour adjustments grouped and make the separate-copy save action explicit.
- Preserve original photo pixels and do not silently downscale output.

### Film School
- Present lessons as short practical learning, not a technical manual.
- Explain that a learner can try the skill in the relevant Studio workspace and return to the lesson.
- Keep lesson progress, search, practice tasks and repeatability.

### 3D scenes
- Treat 3D as a guided creative workspace, not a professional 3D package by default.
- The first path should be choose a model, place it in the scene, adjust size/position, preview motion, and save the scene.
- Put actor depth, animation curves, keyframes, compositing and export controls behind clearly named advanced areas.
- Explain preview/export parity honestly; never promise that a scene appears in a finished movie unless that exact path is supported and verified.
- Keep device capability and memory limits visible before heavy scene operations, especially on older phones.

## Scope and validation note

This batch adds beginner workflow signposts to Movie and Audio, clearer Photo guidance, and a friendlier Film School introduction. It does not claim a complete redesign of every timeline, mixer control, 3D scene editor or physical-device experience. The Scanner build failure currently blocks whole-app Android and Studio JVM CI; Scanner source is outside this design batch and is intentionally left untouched. Studio-specific validation must still be distinguished from whole-app compilation.


## Third design batch — working areas and learning cards

- Audio layer controls now use familiar words for listening, volume, left/right sound position, bass, middle tones, treble and room effect. Detailed processing remains behind the existing per-layer expansion so the beginner path stays calm.
- Film School lesson cards now use a full-width visual, clear lesson number/completion state, step count and practice cue. The lesson content, search, completion storage and repeatability remain intact.
- The 3D scene workspace now explains the first-time path in four simple steps: choose, place, adjust and preview. It clarifies that this is the character setup preview and directs users to check the movie preview for the composited result before export. Memory and older-device cautions remain visible.

This batch changes presentation and explanatory labels only; it does not claim to complete the GPU compositor, 3D-to-movie export parity, or physical-device validation.
