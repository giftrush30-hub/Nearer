# Batch 8 Integration Audit

Audit date: 2026-12-13  
Scope: Home Online/Offline mode, Nearby discovery, Online Chats, account session handling, and current backup/restore coverage.

## Verified in the current main-branch implementation

### Online and Offline mode
- The Home setting is persisted as `nearer_local/online_mode`.
- Changing the setting updates the online-mode state and its explanatory status message; it does not stop or reconfigure the Nearby transport service.
- Online Chats are gated by the global Online setting. When Online mode is off, the Chats mode policy resolves to Nearby.
- The Chats screen also resets its selected route to Nearby when the global Online setting becomes false.
- Nearby sharing and local chats therefore remain available independently of the online account connection.

### Nearby discovery
- Discovery startup is gated by onboarding completion, runtime permissions, an available Wi-Fi or Bluetooth radio, and Location services on Android 8–11.
- Fresh installs default to discoverable after onboarding. A previously saved opt-out remains false and is respected.
- The Nearby transport is started independently of the Online/Offline setting.
- Discovery does not silently auto-connect to every discovered peer; a user connection action is still required.
- The app can report readiness, but real-world discovery and connection success still require testing with physical phones.

### Online Chats and account session
- Online Chats use the existing NeaRer-to-GiftRush server API bridge; no new backend or Supabase schema was introduced in this batch.
- The encrypted Android Keystore session store keeps the access and refresh tokens together.
- An authenticated request can attempt one serialized refresh after HTTP 401 when a refresh token exists. Terminal refresh failures clear the session; transient failures do not automatically clear it.
- The existing request-based API is polled while Online Chats is open: the selected conversation every 10 seconds and the inbox every 30 seconds. This is not realtime push delivery.

### Backup and restore: current limitation
- The current user-facing Backup & Restore feature is an encrypted chat-message-history backup only.
- It supports up to 500 messages and validates the imported archive before writing it.
- It does not back up photos, videos, voice notes, contacts, account credentials, device keys, app settings, or other local files.
- This must not be described as a complete phone or full-app backup. Broader backup coverage remains future work and needs separate design, privacy, storage, and restore decisions.

## Integration checks still requiring physical-device acceptance

The following cannot be honestly certified by repository CI alone:
1. Two-phone discovery after onboarding, including the saved hide-yourself opt-out.
2. Nearby chat and file transfer while Online mode is off and mobile data is disabled.
3. Online account sign-in, token refresh, incoming messages, and failure recovery on a real network.
4. Wi-Fi throughput versus Bluetooth fallback across supported phone models. The code contains a mutually negotiated one-to-one high-speed topology, but this audit does not claim that every device will select Wi-Fi or achieve a specific speed.
5. Permission revocation, radio-off recovery, app background/foreground transitions, and low-memory behaviour.
6. Sending the NeaRer APK and other installed apps between compatible Android devices.

## Scope protection
- No Studio code is included.
- No APK build or emulator run is included.
- Existing backend identifiers, API routes, storage names, and compatibility fields remain internal implementation details; visible app copy should use NeaRer branding.
- Older conflicting Chats PRs are not merged simply to reuse their changes. They require a fresh review against current main.
