# NeaRer Batch 9 — Device Acceptance Matrix

Date: 2026-12-13  
Status: Prepared for physical-device execution; no device results are claimed by this document.

This matrix turns the remaining integration risks into repeatable tests. Run each test on at least two physical Android phones where applicable. Record device model, Android version, app build/commit, radio state, permission state, result, and any error text.

## A. Onboarding and discoverability

| ID | Setup and action | Expected result |
|---|---|---|
| A1 | Fresh install; complete onboarding; grant requested nearby permissions; enable Wi-Fi and Bluetooth. | Nearby discovery starts without requiring the user to open a separate discovery screen. |
| A2 | On a device with a saved hide-yourself choice, close and reopen NeaRer. | The device remains hidden; the saved opt-out is not overwritten by the fresh-install default. |
| A3 | Re-enable visibility from the app. | Discovery can resume after permissions and radio readiness are satisfied. |
| A4 | Deny a required permission, then grant it in Android Settings and return to NeaRer. | Discovery remains paused while denied and can resume after the permission is granted. |
| A5 | Disable both Wi-Fi and Bluetooth, then enable one radio and then both. | No discovery while both are unavailable; discovery can resume with either supported radio; app recommends both for best experience. |
| A6 | Android 8–11 only: disable Location services, then enable them. | Discovery pauses while Location services are disabled and resumes when enabled. |

## B. Online/Offline separation

| ID | Setup and action | Expected result |
|---|---|---|
| B1 | Sign in while Online mode is enabled; open Chats and select Online. | Online inbox and conversations load when network and account session are valid. |
| B2 | Turn Online mode off while viewing an Online conversation. | Chats returns to Nearby; online conversation selection and new-chat search are cleared from the active view. |
| B3 | With Online mode off, disable mobile data and Wi-Fi internet access but keep Bluetooth available. | Local Nearby features remain available; no online account request is required for local chat. |
| B4 | Turn Online mode on without internet access. | NeaRer explains that internet is needed for online features; it must not disable local Nearby features. |
| B5 | Restore internet after a transient failure. | Online requests can recover without forcing the user to recreate a valid local profile. |

## C. Nearby chat and file transfer

| ID | Setup and action | Expected result |
|---|---|---|
| C1 | Two devices, both visible and ready; discover and connect with explicit user action. | Each device sees the other with the correct NeaRer profile identity; no silent auto-connection occurs. |
| C2 | Send a short text message in Nearby mode in both directions. | Messages arrive and persist locally on both devices. |
| C3 | Transfer a small photo, video, document, and audio file. | Files arrive intact and are visible in the receiving device's file destination. |
| C4 | Transfer a large file while screen is on, then repeat with app backgrounded where supported. | Transfer state and progress remain truthful; interruption is recoverable and does not report a false success. |
| C5 | Revoke nearby permission or disable the active radio during discovery/transfer. | Discovery/transfer pauses or fails with a clear explanation; no crash or endless "connecting" state. |
| C6 | Re-enable permission/radio and retry. | The user can recover without reinstalling or clearing app data. |

## D. Wi-Fi and Bluetooth behaviour

- Nearby Connections can negotiate available transports; this app-level audit does not certify that Wi-Fi will win on every phone or that a particular throughput will be achieved.
- Wi-Fi Direct is separately present in the codebase. Validate its actual group formation, socket setup, data integrity, and fallback on the target devices.
- The high-speed topology is a mutually negotiated one-to-one Point-to-Point mode. It falls back to Cluster for multiple peers, unsupported peers, or peers that are not both ready.
- Record actual throughput in MB/s for at least three file sizes and compare Wi-Fi Direct, Nearby Connections, and Bluetooth fallback where the devices expose those paths.
- Do not display a speed estimate as measured throughput. The UI should show measured transfer rate only while bytes are actively moving.

## E. APK and installed-app sharing

| ID | Setup and action | Expected result |
|---|---|---|
| E1 | Open Share > Apps and locate NeaRer in the installed-app picker. | NeaRer APK is available for sharing where Android package visibility and installer source allow it. |
| E2 | Send NeaRer APK to a second compatible Android device. | File arrives intact; receiver sees clear install guidance and Android's normal package-install confirmation. |
| E3 | Send another shareable installed app. | APK availability is reported honestly; apps without an accessible APK are not presented as sendable. |
| E4 | Cancel installation or deny unknown-app installation permission. | NeaRer respects Android's security controls and does not bypass them. |

## F. Online account and recovery

| ID | Setup and action | Expected result |
|---|---|---|
| F1 | Sign in with a valid account over a working network. | Online session is stored using the existing encrypted session store. |
| F2 | Let an access token expire and make an authenticated request while the refresh token is valid. | A single serialized refresh is attempted and the request can retry once. |
| F3 | Simulate a transient network failure during refresh. | A transient failure does not incorrectly erase a recoverable session. |
| F4 | Use an invalid/expired refresh token. | Terminal authentication failure clears the unusable session and asks the user to sign in again. |
| F5 | Receive a message while Online Chats is open. | Selected conversation refreshes on its configured polling interval; inbox refreshes while inbox is open. This is polling, not push delivery. |

## G. Backup and restore

| ID | Setup and action | Expected result |
|---|---|---|
| G1 | Export chat history with a valid recovery password. | Encrypted archive is created through Android's document picker. |
| G2 | Restore archive on the same or another device with the correct password. | Valid messages are restored and merged without overwriting current local messages on ID conflicts. |
| G3 | Restore with a wrong password or modified archive. | Restore fails without changing existing local messages. |
| G4 | Inspect current backup scope. | UI clearly states that this feature backs up chat messages only (up to 500); it does not imply media, contacts, settings, account credentials, or full-device backup. |

## Known implementation boundaries to keep visible

1. Backup & Restore currently covers encrypted chat message history only (up to 500 messages).
2. Mesh relay/forwarding is intentionally disabled. It must remain disabled until explicit consent onboarding, privacy controls, abuse prevention, and lifecycle safeguards are implemented and tested.
3. Wi-Fi preference is not guaranteed by Nearby Connections transport negotiation. Physical measurements are required before promising Wi-Fi priority or a speed.
4. Android system permissions, package installer prompts, radio behaviour, and manufacturer background restrictions require physical-device tests.
5. CI and source compilation do not replace any of the above device tests.

## Result recording template

For each test, record:
- Test ID:
- Device model / Android version:
- NeaRer commit or build:
- Setup (radios, internet, permissions, visibility):
- Result: Pass / Fail / Blocked:
- Actual behaviour:
- Error text / log reference:
- Retest notes:
