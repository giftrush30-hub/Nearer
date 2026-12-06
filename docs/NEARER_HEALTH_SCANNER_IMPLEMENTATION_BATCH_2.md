# NeaRer Health Scanner — Implementation Batch 2

This batch adds reusable offline foundations for six connected work areas. It is not a medical device validation claim.

## 1. Guided face actions
A pure action checker evaluates front-camera head yaw, ML Kit smile probability and eye-open probabilities. It deliberately treats mouth-open as unverified because the current ML Kit configuration does not provide a dependable mouth-open classifier. A guided prompt must not claim the action was detected when it was not.

## 2. Rear-camera skin and wound capture
ScannerRearPhotoPurpose supplies plain-language capture instructions for skin, wounds, eye appearance and mouth appearance. These are capture guides only; no skin, wound, jaundice, anaemia or oral-cancer classifier is bundled. The capture-purpose catalogue is in place, but the dedicated rear-camera preview/capture screen and user-approved private photo retention are still outstanding. Avoid flash directly into the eye.

## 3. Local examination records
ScannerHealthRecordStore stores only explicitly saved text observations. It encrypts each record using AES-GCM and an Android Keystore key. The repository does not store photos/audio, upload records, or infer diagnoses. A future UI must explain local-only storage, obtain an explicit Save action, and offer deletion/export controls. Android backup policy and device migration behavior still need review.

## 4. Camera/flash pulse research foundation
ScannerPulseEstimator accepts a time series of red-channel brightness samples and applies basic quality gates, smoothing and peak interval estimation. It requires at least 10 seconds at 30 fps and returns an explicitly labelled estimate only. A CameraX RGBA ImageAnalysis frame sampler is now provided to feed this estimator without retaining image frames. The caller still needs to bind it to a rear-camera session, enable/disable torch safely, and handle user guidance. This is not an ECG and is not clinically validated. Real capture must control exposure/torch, reject motion and poor contact, verify camera frame timing, and be tested across phone models and skin tones before display to users.

## 5. Cough and voice capture foundation
ScannerHealthAudioRules only checks basic recording duration and supplies a warning. It does not classify coughs, breathing sounds, speech or disease. A local MediaRecorder utility now creates short AAC recordings in app cache; it has an explicit keep/discard finish action and deletes recordings by default. A permission-aware user-facing recording screen, playback/retention controls and any cough/voice model are still outstanding. No cloud processing is included.

## 6. Breathing assessment foundation
ScannerBreathingTools converts a manually counted breath total over a known duration into a per-minute estimate. It is not an automatic respiratory-rate sensor. Existing manual 30-second count remains the user-facing path; a future timed guided flow should include rest guidance, pause/stop controls and clear repeat instructions.

## Safety and validation boundary
- No phone-only BP, SpO2, glucose, malaria, HIV, ECG, internal-organ imaging or broad disease diagnosis is claimed.
- Skin/eye/mouth/wound images are observations, not diagnoses.
- Do not use these tools to delay urgent care.
- No physical-device camera, flash, microphone, low-light, Android-version, airplane-mode or clinical validation is claimed by this code batch.
- Nigerian users, including a broad range of darker skin tones, must be included in validation.
