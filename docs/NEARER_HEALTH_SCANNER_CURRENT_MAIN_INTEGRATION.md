# Health Scanner integration on current main

Date: 2026-12-06

## Integration branch

- Branch: `integration/health-scanner-on-current-main`
- Pull request: https://github.com/giftrush30-hub/Nearer/pull/514
- Scanner integration fix: `818843a51d15f37ccee9e5b167f0304a6560d7dd` (removed invalid Compose weight imports from two camera screens).
- Latest main sync merge commit: `afefefb9c54ae7f60628bb8d86ba7fc2359fc7de`.
- Latest main included in this branch: `1520d7ccbe31788dd766ced4dbf251965c21164b`.
- Branch comparison against main: 45 commits ahead, 0 behind at the time of this report.
- PR #514 remains draft and is not merged.
- Previous PR #506 is closed as superseded; its branch remains for history.

## Scanner modules integrated

- Scanner catalogue and workspace, connected from the More hub.
- Offline QR/barcode reader.
- Colour sampling and sound analysis screens.
- Multi-page document capture and local PDF assembly.
- Guided Health screens, front-camera face guidance and rear-camera photo capture.
- Experimental fingertip pulse capture and cough/voice recording.
- Encrypted local Health text records and media vault with explicit save/delete, in-app photo preview and audio playback through short-lived decrypted cache files.
- Scanner JVM tests and Health Scanner roadmap/implementation documentation.
- Optional camera hardware declaration, CAMERA permission, CameraX 1.4.2 and bundled ML Kit face detection 16.1.7.

## Latest main / Studio sync

The branch now includes the newer main commit `1520d7cc` and its Studio work, including:
- Independent movie audio lanes and per-lane volume/position controls.
- Movie timeline playhead, frame stepping, trim/split and undo/redo integration.
- Audio/video export mixing and playback validation.
- Export speed, memory and thermal diagnostics.
- 3D preview/export scene parity policies and tests.
- Studio native runtime validation workflow and updated completion checklist.

These Studio files were copied from the exact current-main commit into the integration tree, then recorded in a merge commit with both main and Scanner integration as parents. This preserves Scanner work while keeping the branch current with main.

## Validation

On the immediately preceding Scanner-only commit `818843a`:
- NeaRer Word validation passed.
- Library SQLite/Robolectric JVM validation passed.
- Android JVM tests and Android manifest processing passed.
- Android instrumentation-source compilation was still running when the latest main sync was made; its result does not validate the newer merge commit.

A fresh full validation is required for the latest merge commit `afefefb`. The Android workflow is configured not to build an APK unless a manual APK request is explicitly supplied; no APK was requested or produced. Library JVM validation runs without an emulator.

## Known product gaps

- No diagnostic classifier for skin, wounds, eye, mouth, cough or voice.
- Fingertip pulse estimator remains experimental and clinically unvalidated.
- Saved photo and audio preview/playback now exist through temporary decrypted cache files; verify cleanup and behaviour on real devices before release.
- No phone-only blood pressure, oxygen saturation, glucose, malaria, HIV, ECG or internal-organ imaging claims.
- No physical-device, camera/flash/microphone, clinical, low-light, or Android 7/8 compatibility testing is claimed.
- The Scanner integration is not yet merged into `main`.


## Latest Scanner reliability batch

- Fixed the face-mouth guidance point type mismatch that prevented Kotlin compilation.
- Added private in-app preview for encrypted saved health photos. Preview decoding is downsampled to a maximum 1,600-pixel longest edge to reduce memory pressure on older phones.
- Temporary decrypted preview files are deleted when the preview closes or the screen is disposed; the encrypted original remains in the private vault until the user deletes it.
- Audio recordings have a hard 20-second capture limit and encrypted in-app playback with temporary cache cleanup.
- These changes require fresh CI on the latest commit. No emulator, APK build, or physical-device test is claimed.
