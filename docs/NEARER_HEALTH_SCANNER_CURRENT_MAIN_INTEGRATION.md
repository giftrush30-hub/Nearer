# Health Scanner integration on current main

Date: 2026-12-06

## Integration branch

- Branch: `integration/health-scanner-on-current-main`
- Pull request: https://github.com/giftrush30-hub/Nearer/pull/514
- Latest merge commit: `aced97c5d395ba3783b4b5159446a0f58aad6976`
- Base: current `main` commit `6d43f35b40086aa7b6d7c533892ff0cec301b847`
- Branch is 41 commits ahead and 0 behind main at the time of this report.
- PR #514 is draft and mergeable; it is not merged.
- Previous PR #506 is closed as superseded; its branch remains for history.

## Ported into current main-based branch

- Scanner catalogue and workspace.
- Offline QR/barcode reader.
- Colour sampling and sound analysis screens.
- Multi-page document capture and local PDF assembly.
- Guided Health screens, front-camera face guidance and rear-camera photo capture.
- Experimental fingertip pulse capture and cough/voice recording.
- Encrypted local Health text records and encrypted media save/list/delete.
- Scanner JVM tests and Health Scanner roadmap/implementation documentation.
- More-hub navigation entry and Scanner workspace route in the current `MainActivity.kt`.
- Optional camera hardware declaration, CAMERA permission, CameraX 1.4.2 and bundled ML Kit face detection 16.1.7.
- Main's newer Studio project/workspace changes and accompanying experience documentation were synced before creating the merge commit.

## Validation

A pull-request CI run was started for the exact merge commit:
- Android validation and APK workflow: run ID `47605349879`, currently in progress at report time.
- Library SQLite JVM validation: run ID `47605350015`, currently in progress at report time.
- NeaRer Word validation: run ID `47605349867`, currently in progress at report time.

The Android workflow runs JVM tests, Android manifest processing, instrumentation-source compilation and diagnostic lint. The workflow's APK build is conditional on an explicit manual input; no APK was requested or produced.

No physical-device, camera/flash/microphone, clinical, low-light, or Android 7/8 compatibility testing is claimed. Do not merge until the Android validation result is reviewed and any failures are fixed.

## Known product gaps

- No diagnostic classifier for skin, wounds, eye, mouth, cough or voice.
- Fingertip pulse estimator remains experimental and clinically unvalidated.
- Private media currently supports encrypted save/list/delete; in-app photo viewing and audio playback remain unfinished.
- No phone-only blood pressure, oxygen saturation, glucose, malaria, HIV, ECG or internal-organ imaging claims.
- The Scanner is not yet merged into `main`.
