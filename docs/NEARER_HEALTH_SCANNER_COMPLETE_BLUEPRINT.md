# NeaRer Health Scanner — Complete Product, Research and Validation Blueprint

**Status:** Product/design specification for the Scanner foundation PR. This document does not claim that the medical examination models are implemented, clinically validated, or cleared for diagnostic use.

**Non-negotiable product decision:** The guided, OPay-style face/body examination is an additional capture experience. It does not replace any Health Scanner ideas previously agreed. NeaRer keeps the complete set of feasible phone-only examination methods and combines them in one personal health workspace.

## 1. Product promise and boundaries

NeaRer Health Scanner is a guided collection of focused self-checks and monitoring tools using only hardware already built into an ordinary Android phone:

- Front and rear cameras, including the built-in flash where suitable.
- Microphone and speaker.
- Accelerometer and gyroscope.
- Screen, processor and local storage.

No external camera, medical probe, wearable, electrode, lens attachment, thermometer, blood-pressure cuff or other accessory is part of this product scope.

The app can capture visible signs, sounds, movement and selected optical signals. It cannot see through the body. Ordinary phone cameras and speakers cannot produce clinical X-ray, CT, MRI or ultrasound images of internal organs. A software model must never invent an internal scan.

The product distinguishes four kinds of capability:

1. **Measurement:** a signal such as pulse rate, with a defined measurement method and reference validation.
2. **Screening support:** a disease-specific model that identifies a pattern associated with a condition and recommends appropriate clinical confirmation.
3. **Monitoring:** repeatable observations, such as wound photographs or movement tests, compared over time.
4. **Education/self-check:** guided observations and symptom questions that help a person decide what to do next, without claiming a medical diagnosis.

A normal or inconclusive phone result must never be presented as proof that the person is healthy.

## 2. One system, multiple examination routes

The existing guided Health self-check remains the entry point. It should grow into a modular examination workspace rather than a single all-purpose AI diagnosis button.

### A. Guided face and body examination (additional capture experience)

Use an interactive instruction sequence similar in familiarity to identity-verification flows, but make the health purpose and privacy consent explicit.

Possible prompts, shown one at a time:

- “Look straight at the camera.”
- “Move a little closer until your face fits inside the guide.”
- “Turn your head slowly to the left, then to the right.”
- “Smile gently.”
- “Raise your eyebrows.”
- “Close both eyes, then open them.”
- “Open your mouth.”
- “Show your tongue.”
- “Look at the small dot on the screen.”
- “Read this short sentence.”
- “Take a comfortable breath.”

The app checks framing, lighting, focus, movement blur and whether the requested action was completed. It captures only the frames/audio needed for the selected examination. It must not record continuously in the background.

These prompts are not all one combined disease detector. Each action feeds only a suitable, separately validated analysis:
- Neutral face video: candidate facial remote photoplethysmography (rPPG) for heart-rate measurement.
- Smile, eyebrow raise and eye closure: facial movement symmetry and longitudinal facial-nerve monitoring.
- Mouth open/tongue shown: visible oral and tongue lesion observation.
- Lower eyelid gently shown: conjunctival pallor analysis for anaemia screening.
- Sclera/eye close-up: visible eye changes and jaundice-related colour estimation.
- Head/eye movement tasks: experimental oculomotor measures; do not claim diagnosis from simple eye tracking.
- Spoken phrase: disease-specific speech/voice analysis only where evidence and validation support it.
- Breathing prompt: count or estimate respiratory rate only when the chosen method is validated for that device and capture setup.

A face scan is not identity verification. Do not silently retain face templates, infer identity, or use health video for advertising, training or unrelated purposes.

### B. Existing examination catalogue — preserve all viable ideas

| Examination | Phone input | Intended output | Product status |
|---|---|---|---|
| Skin and visible lesions | Rear-camera photos/video | Flag visible patterns; track changing spots | Research-backed screening candidate; local validation required |
| Eye and sclera | Guided close-up photo | Visible changes; jaundice-related colour estimate | Candidate screening support; lab/clinical confirmation |
| Anaemia-related pallor | Lower-eyelid/conjunctiva photo | Risk flag or estimate only if model is independently validated | Promising research; never replace CBC |
| Mouth/tongue | Guided mouth photo/video | Visible ulcers, patches or suspicious areas | Referral support only; no cancer diagnosis |
| Wound/ulcer | Guided rear-camera photos | Size/appearance tracking; possible infection warning signs | Monitoring and triage candidate |
| Heart rate/pulse | Facial video rPPG or camera/flash fingertip PPG | Pulse rate and signal quality | Best-supported phone optical measurement; validate on target phones |
| Respiratory | Microphone cough/voice, guided breathing, camera movement | Disease-specific screening or breathing-rate estimate | Separate models; not a universal lung diagnosis |
| Voice/speech | Short spoken phrase | Change in voice, articulation or rhythm | Research/monitoring candidate; condition-specific |
| Movement/tremor | Accelerometer, gyroscope, camera and guided tapping | Tremor/tapping/gait/balance trends | Monitoring and screening research |
| Facial movement | Front camera | Asymmetry and movement range over time | Monitoring/referral support |
| Eye movement | Front camera plus on-screen target | Basic oculomotor metrics | Experimental on phones; tablet research does not automatically transfer |
| Circulation/capillary refill | Guided skin press and camera video | Refill-time observation | Experimental only; not shock diagnosis |
| General symptom review | User answers | Structured symptom summary and urgency guidance | Rules-based, clinically reviewed content |
| Personal health history | Local records | Dated reports and trends | Local-first record feature; consent and encryption required |

Keep other brainstormed areas in the research backlog even where no safe phone-only method is currently established. Do not remove them from the roadmap merely because they cannot be released now.

### C. Areas explicitly not to advertise as phone-only medical tests

- Blood pressure: not ready for clinical use from a general smartphone alone.
- Blood oxygen saturation: do not substitute facial colour or unvalidated camera estimates for a pulse oximeter.
- Blood glucose or HbA1c: experimental optical estimation is not a glucose test and current accuracy is insufficient.
- Malaria, HIV and other infections: no reliable phone-only diagnosis; these require appropriate biological testing.
- ECG/heart rhythm diagnosis: ordinary camera pulse is not an ECG.
- Internal organs, bones or hidden tumours: no X-ray/CT/MRI/ultrasound capability in an unmodified phone.
- Broad “detect all diseases” or “full-body scan” claims: prohibited product language.

## 3. Research evidence and what it means

The references below are leads for product design, not permission to copy proprietary code, models, datasets or clinical claims. Review licences and obtain permissions before using any implementation or dataset.

### Facial video and vital signals

- A 2026 *Nature* study evaluated facial-video rPPG for passive heart-rate and resting-heart-rate monitoring using 192,353 development videos from 485 participants and 162,546 validation videos from 211 participants. It reported mean absolute percentage error below 10% across three skin-tone groups. This is a strong research lead for a dedicated heart-rate module, not proof that every Android front camera will work equally well. https://doi.org/10.1038/s41586-026-10507-6
- A November 2026 prospective hospital-at-home study compared camera-app vital estimates with nurse measurements in 91 patients. Agreement was moderate for heart rate (ICC 0.71), low for respiratory rate (0.37), and poor for systolic BP (0.21), diastolic BP (-0.03) and SpO2 (0.06). Darker skin categories were associated with substantial bias in diastolic BP estimation. This is a direct warning against bundling all camera-derived vitals as equally reliable. https://doi.org/10.1186/s12938-026-01654-y
- A 2026 smartphone rPPG HbA1c feasibility study included 1,085 adults and reported mean absolute error 1.22 percentage points, systematic underestimation, and insufficient classification performance for clinical use. Do not implement or advertise HbA1c/glucose estimation as a health test. https://doi.org/10.2196/104282

### Eye movement and neurological monitoring

- A 2025 iPad study compared front-camera eye-movement metrics against a clinical eye tracker in 25 participants (10 with Parkinson's disease, 15 controls). It supports further research into guided saccade tasks, but it used an iPad and small study cohort; it does not establish a validated Android-phone Parkinson's test. https://doi.org/10.1038/s41531-025-01079-9
- A 2020 study demonstrated smartphone-based eye tracking without additional hardware, but eye tracking feasibility is not the same as disease diagnosis. https://doi.org/10.1038/s41467-020-18360-5

### Existing research leads retained from earlier Health Scanner work

- NiADA smartphone lower-eyelid image analysis for haemoglobin estimation; prospective clinical comparison reported in 2,476 participants. Treat as a candidate requiring independent Nigerian validation and laboratory confirmation. https://pmc.ncbi.nlm.nih.gov/articles/PMC12367197/
- Smartphone sclera/forehead/lower-eyelid colour analysis for bilirubin/jaundice estimation; screening/monitoring only, with laboratory confirmation.
- Smartphone skin-image AI studies for visible skin conditions; external validation, dark-skin representation and phone-camera variation remain critical.
- Smartphone cough-audio studies for specific respiratory conditions such as COPD; do not generalise one model to pneumonia, asthma or every cough.
- Smartphone wound/diabetic-foot photographs for lesion monitoring and referral support; photographs alone cannot confirm infection.
- Smartphone oral-lesion photographs for referral support; not a definitive oral-cancer diagnosis.
- Smartphone voice, tapping, gait and tremor tasks for neurological monitoring; models must be validated for each condition and age group.
- Camera/flash fingertip PPG for pulse rate; this is distinct from ECG and does not establish blood pressure or oxygen saturation.

## 4. Guided examination experience

### Before capture
1. Explain the specific examination and what it can and cannot assess.
2. Ask for explicit consent before camera or microphone capture.
3. Explain whether images/audio will be saved. Default to processing in memory and deleting raw capture after analysis unless the user explicitly chooses to keep it.
4. Check battery, available storage and whether the model is installed locally.
5. Explain that the user can stop or skip at any time.

### During capture
- One simple instruction per screen, with a short example illustration/animation.
- A visible progress indicator and “Why are we doing this?” explanation.
- Live framing guidance: move closer/farther, face the light, hold still, remove obstruction.
- Do not show fake scanner beams or pretend to see through skin.
- Quality failure means “We couldn't get a clear reading. Let's try again,” not a guessed result.
- Offer accessibility alternatives for people who cannot perform a movement or speak the phrase.

### After capture
- Show only outputs supported by the specific model.
- Separate measured values from AI observations and user-reported symptoms.
- Explain uncertainty in ordinary language.
- Give safe next steps, including urgent care guidance where clinically approved.
- Never delay emergency care while asking a person to finish a scan.

## 5. Health record and report design

Each completed examination record should contain:
- Unique local record ID and timestamp.
- Examination name and model/version.
- Phone model, Android version and camera/capture mode where technically available.
- Capture-quality result and any failed/repeated steps.
- Measurement or observation, units and method.
- Confidence or uncertainty only if the model is calibrated to provide it.
- Known limitations and excluded conditions.
- Recommended next step and urgency category, authored/approved by clinical reviewers.
- Reference confirmation status, if a clinician/lab result is later entered by the user.
- Optional user note and optional raw image/audio attachment, only with clear consent.

The report must never fabricate a numeric measurement. If no reliable result is available, store an “unable to assess” status and the reason.

### Local-first storage and privacy
- Keep the first release independent of cloud services and network access.
- Encrypt health records and any retained media at rest using Android Keystore-backed key management.
- Keep health records separate from ordinary app analytics and messaging.
- Provide clear view, export, share and delete controls.
- Sharing is an explicit user action; show the exact report and destination before handing it to Android Sharesheet.
- No automatic sharing to contacts, groups or community.
- Do not upload raw health images/audio in the background.
- Provide a retention policy and a way to remove stored media and records.
- Do not use health data for ads or unrelated personalisation.

## 6. Architecture proposal for Android

Keep the Scanner's existing multi-department structure. Health should be a dedicated department/module with small, testable components:

1. **HealthHome:** explains available examinations and their evidence status.
2. **GuidedExamFlow:** instruction sequence, consent, capture permissions, progress and accessibility.
3. **CaptureQualityGate:** lighting, focus, framing, blur, movement and audio-quality checks.
4. **CaptureAdapters:** CameraX front/rear camera, microphone, accelerometer and gyroscope; no network dependency.
5. **SignalProcessing:** deterministic, independently tested image/audio/motion preprocessing.
6. **HealthModelRegistry:** model ID, version, input requirements, supported phone range, evidence status, calibration and model checksum.
7. **ExamAnalyzers:** one analyzer per validated task; no monolithic “all diseases” model.
8. **SafetyRules:** urgent symptom overrides, contraindications, result wording and escalation rules.
9. **HealthRepository:** encrypted local records, migrations and retention.
10. **HealthReport:** readable on-screen report and user-initiated local PDF/share export.

Use an interface boundary so a missing or unsupported model cannot silently return a result. Models must be optional, versioned assets, size-budgeted and loaded only when needed. If a model is not installed or the phone cannot run it safely, show “Not available on this phone yet” rather than falling back to a cloud service.

No Supabase, Firebase, Vercel or mandatory cloud inference is required for this offline-first scope.

## 7. Evidence and release gates

Use explicit labels consistently in the UI:

- **Available offline:** deterministic non-medical tool that has passed its functional tests.
- **Guided self-check:** instructions and user observations only; not a clinical screening result.
- **Research candidate:** published evidence exists, but independent validation and/or target-device work is outstanding.
- **Needs clinical validation:** model may be prototyped but must not make user-facing disease claims.
- **Not supported:** no adequate phone-only evidence or the task requires external equipment.

A model can advance only after all relevant gates pass:

### Gate 1 — scientific evidence
- Peer-reviewed evidence for the exact input method and target condition.
- Correct comparator/reference standard.
- Sample size, population, exclusions and uncertainty documented.
- No substitution of correlation/AUC for clinically meaningful agreement.

### Gate 2 — Nigerian external validation
- Prospective data collected with ethics approval and informed consent.
- Include diverse Nigerian skin tones, ages, sexes and relevant disease severity.
- Include common Android brands, camera sensors, front/rear camera differences and low/mid-range devices.
- Test daylight, indoor lighting, low light, motion, glasses, facial hair and common capture errors.
- Compare against accepted clinical/laboratory reference tests.
- Report sensitivity, specificity, predictive values, calibration, confidence intervals, subgroup performance and failed-capture rate.
- Independent clinical/statistical review before release.

### Gate 3 — Android engineering
- Offline airplane-mode test.
- Permission denial/revocation handling.
- No capture after leaving the examination screen.
- Memory/thermal/battery tests on low-end supported phones.
- Corrupt/missing model handling.
- Encrypted storage and delete/export tests.
- Unit and instrumentation tests for each capture/analyzer boundary.

### Gate 4 — clinical safety and regulatory review
- Clinician-approved copy, warnings and escalation pathways.
- Review applicable Nigerian medical-device, data-protection and health-data requirements before public deployment.
- Do not call the feature a diagnostic medical device or make regulated claims until the appropriate review and approvals are complete.

## 8. Recommended build sequence

This sequence preserves the complete roadmap while reducing clinical risk.

**Batch A — foundations and guided experience**
- Keep the existing multi-purpose Scanner catalogue.
- Finish the guided Health self-check and guided face/body capture UX.
- Add consent, capture-quality gates, accessibility, skip/retry and clear evidence labels.
- Add local encrypted health record schema and “unable to assess” result type.
- Do not add disease inference yet.

**Batch B — deterministic phone measurements**
- Implement and test camera/flash pulse capture as a measurement prototype with signal-quality rejection.
- Implement manual breathing count and, separately, a camera/motion respiratory-rate research prototype.
- Add phone motion tests for tapping, steadiness and gait as monitoring-only experiments.
- Validate capture reliability across the supported Android fleet.

**Batch C — disease-specific research prototypes**
- Anaemia-related conjunctiva image model.
- Jaundice-related sclera colour model.
- Skin-lesion observation model.
- Wound/ulcer image comparison.
- Oral-lesion observation.
- Cough/voice and facial movement/eye movement analysis.
Each must be independently gated. No model is promoted because another model passed.

**Batch D — clinical validation and controlled release**
- Partner with Nigerian clinicians and a research institution.
- Collect properly consented local validation data against clinical references.
- Calibrate thresholds and assess dark-skin/phone subgroups.
- Release only the models that meet the agreed evidence, safety and regulatory gates.

**Batch E — records and continuity**
- Compare results over time without implying that a trend is a diagnosis.
- Export clinician-friendly reports.
- Add optional clinician-entered laboratory/reference values so phone estimates can be compared with actual tests.

## 9. First-device acceptance checklist

The first target should include Android 8+ only where the actual camera, sensor and ML runtime requirements are met. The app must gracefully mark unsupported hardware rather than silently fail.

- [ ] Front/rear camera permissions are requested only when needed.
- [ ] Camera preview opens, focuses and closes correctly on supported devices.
- [ ] Flash availability is checked before use.
- [ ] Microphone permission is requested only for voice/cough tests.
- [ ] Motion sensor absence is handled.
- [ ] Every guided instruction can be skipped or cancelled.
- [ ] Capture-quality failures never produce medical results.
- [ ] Airplane mode does not break installed offline examinations.
- [ ] No network request is made for local health analysis.
- [ ] Reports persist after process restart and device reboot.
- [ ] Raw media is not retained without explicit consent.
- [ ] Encryption, deletion and export are tested.
- [ ] Model/version and limitation appear in the report.
- [ ] Emergency warning copy tells users not to wait for a scan.
- [ ] Physical-device tests include multiple camera vendors and darker skin tones.

## 10. Decision record

- The original Health Scanner brainstorm remains in scope.
- The OPay-style guided face/body examination is an additional capture method, not a replacement.
- Health Scanner remains phone-only and offline-first.
- Health is one department within the wider NeaRer Scanner; it does not take over the other Scanner departments.
- The first release must not use AI to make unsupported diagnoses. The existing guided self-check and manual breathing count remain self-check tools.
- No internal-body imaging, phone-only BP, SpO2, glucose/HbA1c, ECG, malaria/HIV diagnosis or universal disease detection is claimed.
- The Scanner PR remains draft until its exact-head CI checks pass and the implementation is reviewed. Passing CI is not clinical validation or physical-device acceptance.
