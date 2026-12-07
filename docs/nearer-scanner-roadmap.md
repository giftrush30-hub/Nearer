# NeaRer Scanner — product and engineering roadmap

**Status:** offline multi-purpose foundation with first local tools implemented  
**Product promise:** One phone. One scanner. Many possibilities.  
**First-release constraints:** offline-first, no AI, no cloud dependency, no external equipment.

## Implementation update — 7 December 2026

The reliability work from PR #553 is merged into `main`. The follow-on Scanner batch is being validated in PR #561; it is not yet merged or release-validated.

This follow-on batch adds:
- On-device page boundary detection and four-corner perspective correction using bounded image processing and Android graphics APIs. Users explicitly start the correction and are asked to review the result. Manual trim remains available when detection fails.
- Tests for page-edge detection, blank/invalid image rejection and perspective correction.
- An interactive body map that opens the existing guided face, eye, mouth, skin/wound, movement and breathing observations. The map is a navigation aid, not a body scan or internal-organ analysis.
- A private health timeline that compares the two latest user-saved manual breathing counts only. It reports the numerical difference without describing it as healthy, harmful or clinically meaningful.
- Timestamps on private health notes and an explicit user-triggered text report export. Exported copies are written only to the destination the user chooses; they are outside the app's encrypted private storage and the UI warns the user to keep them private.
- Off-main-thread encryption of saved health photos, duplicate-capture guards, camera lifecycle cleanup and bounds on private record/media reads and writes.

The page-edge detector is a convenience aid, not a guarantee. Low contrast, busy backgrounds, curled pages and unusual page shapes can defeat automatic detection; users must review the result and can use manual trim instead. No AI, cloud processing, OCR, medical diagnosis or new external equipment is added.

Still not claimed complete:
- OCR/text recognition and automatic object dimensions.
- Plant/species identification, exact material identification, authenticity/valuation and broad object recognition.
- Fully unified guided capture/review/result/recovery stages across every Scanner department.
- Validated clinical screening, diagnostic classifiers, and medical accuracy across Nigerian users/devices/skin tones.
- Physical-device checks for camera focus, torch, rotation, low storage, sustained capture, PDF quality, battery and thermal behaviour.
- Android 7 compatibility; the current app minimum remains Android 8 (API 26).

The health report is an optional user export, not a clinician-ready medical report. The timeline compares only saved personal records. Clinical validation and real-phone tests cannot be substituted by JVM/CI checks.

---

## Product shape

NeaRer Scanner is one shared scanning department with multiple focused tools. It is not a health-only feature and it is not eleven disconnected mini-apps. A person can start from a universal scan entry or choose a department. Each tool uses the shared guidance, capture, processing, result, and local-history patterns.

### Departments

1. **Health** — guided face, eye, mouth, skin, wound, pulse, breathing, cough, voice, movement, tremor, posture and circulation checks. A phone-only screening/measurement aid, never a replacement for a clinician or medical device.
2. **Documents** — document capture, crop, perspective correction, clean-up, page ordering, PDF creation, and local text recognition when a suitable offline engine is bundled.
3. **Objects and products** — QR/barcode reading, object photos, colour/shape/size observations, and user-created labels/catalogues. General object identity lookup is advanced recognition, not a guaranteed offline feature.
4. **Nature** — plant/leaf/insect/rock capture, measurements and personal observation records. Species and disease identification are Coming Soon until reliable offline datasets/models and validation exist.
5. **Vehicles and machines** — visible condition/photo records, labels/serial numbers where legible, and basic sound recording/measurement. No claims of mechanical fault diagnosis from a phone microphone.
6. **Space and measurement** — camera-assisted dimensions and room/object capture. Absolute dimensions require a known reference or supported depth capability; 3D reconstruction is device- and scene-dependent.
7. **Sound** — recording, waveform, duration, level and basic frequency/pitch analysis. Identifying a specific machine, animal or song is advanced recognition.
8. **Learning** — QR/barcode, document capture, equation/page capture and offline reference tools. Automatic equation solving or broad diagram interpretation is not part of the no-AI promise.
9. **Fashion and materials** — colour sampling, pattern/texture capture and side-by-side comparison. Exact fabric/material identification is Coming Soon.
10. **Art and collectibles** — photo capture, crop, dimensions, condition notes and personal catalogue. Authenticity, valuation and artist/item identification are not promised.
11. **Human interaction** — gesture, posture, movement and sign-language capture/learning aids. Full sign-language translation and emotion/intent inference are not promised.

Departments are a product taxonomy, not a claim that every proposed scanner is implemented. Each capability must carry an honest availability state and device requirements.

## Shared experience

Every scanner uses the same beginner-friendly flow:

1. **Welcome:** say what this scanner can help with in one short sentence.
2. **Explain:** tell the user what to point at or do, why, and what is needed.
3. **Prepare:** request only the relevant permission, only when the user starts that tool.
4. **Guide:** live framing, simple voice/text prompts, clear progress, pause/repeat/retake controls.
5. **Capture:** show quality feedback and avoid silently accepting unusable input.
6. **Process:** do bounded work off the UI thread; show honest progress and allow cancellation.
7. **Explain results:** state what was observed/measured, confidence or quality limits, and what cannot be concluded.
8. **Save:** user-controlled local history with delete/export controls.

Language rules: short sentences, familiar words, no unexplained technical or medical terms, no frightening wording, and no false certainty. Voice prompts must have text equivalents and a repeat button. Offline voice can use bundled recordings or Android text-to-speech where an installed offline voice is available; the app must not promise offline speech if the device lacks one.

## Offline/no-AI capability policy

- **Available offline** means the feature has a deterministic, non-AI implementation, no network call, and its required data/code ships with the app or is created locally.
- **Coming soon** means it is visible but not usable yet because it needs an offline model, licensed dataset, further research, or additional engineering.
- **Needs validation** means a prototype or measurement may exist, but accuracy, supported devices, lighting, skin-tone coverage, or real-world safety has not been established.
- Internet and AI are separate: a future AI model may run fully on-device. The first release still uses no AI and no network dependency.

Do not add a feature to the Available list merely because it is theoretically possible. Verify the actual implementation and dependencies first.

### Important safety and technical limits

- Camera-based pulse is a signal estimate under suitable conditions, not an ECG or diagnosis.
- Phone-only blood pressure, oxygen saturation, blood glucose, infectious-disease tests, internal-organ imaging and similar medical claims are excluded unless independently validated for the exact method and devices.
- A phone camera cannot see inside the body like X-ray, CT, MRI or ultrasound.
- Health outputs must distinguish an observation from a diagnosis, show capture quality and limitations, and explain when to seek professional help.
- Medical models and measurement methods require independent clinical validation across devices, lighting conditions and a broad range of skin tones before release.
- Sound level from an uncalibrated phone is an estimate, not a certified meter.
- Camera measurements need a known scale/reference and must disclose error margins.
- Do not upload images/audio or use cloud services. Local storage must be opt-in where content is sensitive, with clear deletion controls and protected storage.

## Engineering architecture

Keep the shared engine small and modular:

- **Catalogue/policy:** departments, feature descriptions, availability states, permissions and capability requirements.
- **Capture adapters:** CameraX camera capture, Android audio recording, and motion sensors. Request permissions just in time.
- **Processing adapters:** isolated deterministic algorithms with bounded memory/CPU use and explicit cancellation.
- **Guided session:** shared state machine for starting a guide, moving forward/back, pausing, resuming and completing; capture/review/result/recovery stages remain the next extensions.
- **Result model:** measurement/observation, units, capture quality, limitations, timestamp, source feature and schema version.
- **Local repository:** versioned records and user-owned media; avoid retaining raw face/voice data unless explicitly requested.
- **Presentation:** shared live scan frame, progress, voice/text guidance, simple result cards and local history.

Do not build a giant scanner class or put camera/audio/sensor work inside the main activity. Do not add permissions or dependencies until a concrete feature requires them. Use existing app design tokens and Compose conventions. Avoid adding heavy recognition libraries to the base APK without measuring size and device impact.

### Working tools in the current development branch

- The Objects and Products department now has a live CameraX preview and frame-analysis path. Camera luminance is copied with stride-aware sampling to a maximum 1,280-pixel longest edge before ZXing decoding, keeping frame buffers bounded on higher-resolution phones.
- ZXing decodes QR codes and supported common barcode formats directly from camera luminance frames on the phone. No AI model or network request is used by this code reader.
- Camera permission is requested only when the user opens the reader. The camera hardware is optional at install time.
- The reader includes a torch control, scan-again action, readable result and a simple gold scan frame.
- A shared guided-session reducer now powers the Health step-by-step checks. It enforces valid start/next/back/pause/resume/finish transitions, preserves the current step when paused, and shows a clear continue/end card or completion message. The reducer has JVM tests for bounds, progress, pause/resume and invalid transitions. This is the first consumer of the reusable Scanner guide flow; capture/review/result stages are still to be unified.
- The Sound department has an early guided five-second microphone measurement. PCM samples are processed locally to estimate relative digital level, peak and rough pitch; these are not calibrated sound-pressure readings or machine-fault diagnosis.
- Automated decoder tests create a QR code in memory and verify the decoded text, plus empty/invalid-frame handling.
- The Fashion and Materials and Art departments now share an early photo colour tool. The user chooses a photo through Android’s system picker; NeaRer uses bounds-first, power-of-two sampling to keep the decoded longest edge at or below 500 pixels, then returns up to five common colours as hex swatches. The selected photo is not copied into NeaRer’s library. This is colour sampling, not exact fabric/material identification or colour calibration.
- The Documents department has a multi-page capture path: CameraX captures pages one at a time, the user can select pages, move a selected page earlier or later, remove or rotate the selected page, and NeaRer combines the pages into one PDF in NeaRer's private app storage. The user can export the PDF through Android's system file picker. Temporary page images are removed after a successful save or when the capture screen closes. File-based PDF creation and rotation now inspect image bounds first and decode at a power-of-two sample size capped to a 2,400-pixel longest edge, reducing peak bitmap memory on older phones. The capture screen also includes a private on-device PDF library: it lists saved PDFs newest-first, shows their file sizes, exports any saved document through Android's system file picker, and deletes selected PDFs without touching temporary page photos. The page strip now shows downsampled visual thumbnails decoded off the UI thread, with bounded 360-pixel previews and a selected-page highlight; thumbnail sampling policy has JVM coverage. PDF creation now writes the document to a temporary file and processes one compressed page at a time, rather than holding all page JPEGs in memory together. It syncs the completed file and uses an atomic replace where the filesystem supports it; a fallback replace is used otherwise. A failed encode leaves the previous PDF untouched and cleans up the temporary file. Temporary page cleanup waits for queued capture/PDF work to finish before deleting files, and PDF names include milliseconds to avoid same-second collisions. Tests cover sample-size policy, single-page and multi-page PDF output, empty-document rejection, page rotation, PDF-only library listing/deletion, human-readable sizes and thumbnail sampling. Automatic edge detection, perspective correction and image cleanup remain outstanding.
- These are first implementations, not a claim that the departments are complete. Camera focus, torch, rotation, device compatibility, low-storage handling, airplane-mode behaviour and actual printed-page quality still require physical-device testing. The completed PDF can be exported through Android’s system file picker. Actual camera focus, page quality and export behaviour still need physical-device testing.
- A shared local Recent Scanner Activity list now records privacy-minimal events for QR/barcode scans (format only, never the scanned payload), sound readings, photo colour sampling (colour values only, never the source photo) and PDF creation (page count only). It is bounded to 80 entries and users can remove individual entries or clear the list. Health records, photos, audio and notes remain in the separate protected Health area and are never copied into general Scanner activity. JVM tests cover encoding/decoding, health exclusion, malformed/unknown versions and entry bounds. Additional tests cover stride-aware QR frame sampling, bounded photo sampling and the shared guided-session reducer.

## First implementation sequence

### Batch 1 — foundation
- Define catalogue and availability policy.
- Add tests for stable department IDs, unique entries, user-facing copy and status classification.
- Audit existing camera, microphone, QR/barcode and sensor support before adding dependencies.
- Create a feature-by-feature offline feasibility and permission matrix.

### Batch 2 — universal experience
- Add Scanner home and department navigation.
- Add shared beginner-friendly guided-session state machine.
- Add permission rationale, cancellation, retry and lifecycle handling.
- Add offline voice/text instruction provider with a graceful no-voice fallback.

### Batch 3 — first real offline tools
Prioritise QR/barcode (existing ZXing dependency), document image capture/crop, colour/shape observation, and basic sound level and rough pitch measurement (early offline tool now implemented), and photo colour sampling for Fashion and Art (early offline tool now implemented). Select OCR only after choosing and bundling a genuinely offline non-AI engine. Health tools are implemented separately with stricter safety gates.

### Batch 4 — health guided examination
The first guided self-check experience is now present in the development branch. It includes plain-language, step-by-step guidance for face/skin observations, eyes, mouth/tongue, wound observation, movement/steadiness and symptom reflection. It also includes a manual 30-second breathing count with a simple breaths-per-minute estimate. These are user observations, not medical diagnoses or validated clinical screening.

The complete health brainstorm remains in scope and must not be discarded:
- Guided face/body examination with an interactive body map, friendly spoken/text prompts, camera framing, pause/repeat/retake and capture-quality feedback.
- Visible skin changes, face symmetry, eye appearance/sclera and lower eyelid/conjunctiva observations, mouth and tongue, and wound photo records with user-controlled comparisons over time.
- Camera-and-flash fingertip pulse estimation, breathing observation/counting, cough and voice/audio capture.
- Movement, tremor, balance, posture, facial symmetry, eye movement and circulation/capillary-refill ideas, each subject to feasibility and safety validation.
- User-reported symptoms, locally controlled personal health records, examination notes, reports and comparisons with earlier records.
- The OPay-like guided face/body interaction is an additional capture experience, not a replacement for any earlier health ideas.

Next health work must implement camera/audio/sensor methods only after checking feasibility and safety, and must distinguish a simple observation from a clinical measurement. Phone-only blood pressure, oxygen saturation, blood glucose, infectious-disease tests, internal-organ imaging, ECG and similar unsupported claims remain excluded. No external medical equipment or attachments are to be required.

### Batch 5 — more departments
Add nature, object, space, vehicle, fashion, art and learning tools one at a time, each with its own feasibility decision, tests, device requirements and truthful status.

## Additional offline tools added in the next implementation batch

- **Manual document cleanup:** selected pages can be converted to grayscale and have contrast increased using a bounded bitmap decode (maximum 2,400-pixel longest edge). Processing runs on the document worker executor and writes a temporary file before replacing the original. This is a simple text-contrast aid, not OCR, automatic border detection or perspective correction.
- **Reference-based size estimator:** users enter a known reference length and the pixel widths of the reference and target from the same image. The app calculates a proportional estimate. It is not an automatic camera ruler; users must measure pixel widths themselves and keep both objects on the same plane.
- **Movement observation:** a ten-second accelerometer capture computes the variation of phone movement. It does not assess a person's gait, balance, tremor or neurological health.
- **Observation notebook:** Nature, Vehicles, Learning, Objects and Art can keep bounded, user-authored text observations locally. It does not identify species, products, faults, artwork authenticity or value. Health notes remain in the separate protected Health record store.
- **Vehicle sound access:** the Vehicles and Machines department can open the existing rough microphone level/pitch reader. The output is not machine-fault diagnosis.
- **Structured non-health result metadata:** recent activity can now retain an optional numeric value, unit, quality note and limitation alongside the privacy-minimal description. The history format is versioned and reads legacy version-1 records; Health entries and raw QR contents remain excluded.

The Space department's first size tool is a manual pixel-width calculator: users supply the known reference length and two pixel widths. It does not yet select a photo or find object edges automatically. The newly added motion, size-estimate, observation encoding and structured-history paths have JVM tests. Document cleanup has pixel-transform tests. Camera, sensor and microphone behavior still requires physical-device validation. No OCR, species identification, object recognition, 3D reconstruction, sign-language translation, fault diagnosis, automatic perspective correction or medical diagnosis is claimed.

## Definition of done for each scanner

- Works with airplane mode enabled after installation.
- No unexpected network requests.
- No AI/model inference in the first release.
- Uses only ordinary built-in phone hardware.
- Requests only the permissions it needs, at the moment they are needed.
- Has clear instructions, accessible text, optional voice, pause/retry/cancel.
- Handles denied permissions, unsupported hardware, poor capture quality, rotation, backgrounding and low storage.
- Saves locally only with clear user control.
- Has unit tests for policies/algorithms and device tests for camera/audio/sensors.
- No unsupported accuracy, diagnosis, compatibility or speed claims.

## Current status and boundaries

The current draft PR contains the multi-department Scanner catalogue and workspace. Implemented local tools are marked Available Offline; other departments retain conservative planned, coming-soon or validation states. It contains a live CameraX QR/barcode reader using ZXing, multi-page document capture-to-PDF with page selection, reordering, rotation, removal and system export, a guided five-second sound measurement tool, and photo colour sampling for Fashion and Art. These tools process locally without AI or network requests. Sound readings are rough microphone estimates, and colour sampling is not material identification or calibrated colour matching. Health work includes guided face capture with basic live face/action cues, rear-camera skin/wound/eye/mouth photo capture, manual breathing count, experimental fingertip pulse estimation, cough/voice recording, encrypted personal health notes, encrypted media storage, private saved-photo preview and saved-audio playback. These are guidance, capture and personal monitoring foundations—not clinical screening or disease classifiers. Document capture now also includes a manual four-edge trim editor. It applies normalized crop insets to a bounded local bitmap off the UI thread and replaces the source page only after a complete temporary-file save; crop geometry has JVM/Robolectric coverage. This is rectangular edge trimming, not automatic edge finding or perspective correction. Remaining document work includes automatic edge finding, perspective correction, cleanup and OCR; universal Scanner history and shared guided-session/results engine; validated health analysis, movement/sensor checks, longitudinal comparisons and complete reports; and substantive tools for the planned departments. No physical-phone validation or release readiness is claimed.
