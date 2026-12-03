# Android ↔ iPhone local-network compatibility notes

Status: research note for the isolated NeaRer iOS / HyperTransfer work
Last reviewed: 3 December 2026

## What must work

NeaRer is expected to support three pairings without an internet dependency for nearby messaging or local file transfer:

- Android ↔ Android: preserve the existing production Nearby Connections path.
- iPhone ↔ iPhone: use Apple-supported native peer discovery / Wi-Fi paths.
- Android ↔ iPhone: use a documented interoperable transport and the same authenticated NeaRer wire protocol.

A successful simulator build or matching codec vector is not proof that two radios can discover, connect, and exchange data. Physical-device tests remain a separate release gate.

## Recommended transport layers

### iPhone ↔ iPhone

Use Network.framework with Bonjour for local-LAN discovery and TCP streams. Apple also supports its own peer-to-peer Wi-Fi through Network.framework when `includePeerToPeer` is enabled. Apple explicitly documents that this peer-to-peer over-the-air protocol is not a third-party interoperability contract, so it must not be treated as the Android bridge.

### Android ↔ iPhone

The conservative compatibility path is standard TCP over the same local Wi-Fi network or a user-enabled hotspot, with DNS-SD / Bonjour service discovery. The Android and iOS sides must agree on the exact service type, frame length byte order, frame cap, handshake envelopes, and application-level authentication.

The LAN link may be internet-free, but both devices still need a common IP path. iOS cannot silently enable Personal Hotspot or force-join an arbitrary Wi-Fi network. The app should give simple, honest instructions if the user must enable a hotspot or join the same Wi-Fi network.

Google's Nearby Connections project is useful research, but its current upstream source tree states that Wi-Fi LAN is the only implemented medium on iOS/macOS. Do not assume Android's full Bluetooth, Wi-Fi Direct, or Wi-Fi Aware transport set is automatically available on iPhone.

### Wi-Fi Aware

Apple supports Wi-Fi Aware on iPhone 12 and later, with iOS 26+, and requires the Wi-Fi Aware entitlement plus user-visible pairing/service setup. Android exposes Wi-Fi Aware from API 26 on capable devices, but hardware/firmware support is optional.

This is a future high-quality peer-to-peer route to investigate, not a guaranteed cross-platform bridge. The same standard name on both platforms does not establish that their discovery, pairing, security setup, and data-path APIs interoperate. Keep it behind runtime capability checks and a separately tested adapter.

## Permissions and privacy

### iOS

- Include `NSLocalNetworkUsageDescription` with a clear explanation before local-network operations.
- Declare the exact Bonjour service types in `NSBonjourServices`.
- Request local-network access while the app is foregrounded, with a friendly explanation; an iOS app operating in the background before permission has been granted can have the request denied without showing the prompt.
- Do not request multicast entitlement unless the app actually sends or receives multicast/broadcast traffic that requires it. Bonjour registration/browsing itself requires local-network permission, but ordinary TCP unicast is not the same as arbitrary multicast.
- Never treat a Bonjour instance name or endpoint address as authenticated NeaRer identity.

### Android

- Keep current runtime permission handling compatible with the app's actual target SDK and supported Android versions.
- On older Android releases, Wi-Fi mDNS reception may require `WifiManager.MulticastLock`; release the lock when discovery stops and avoid holding it continuously because it costs battery.
- The isolated LAN adapter declares `CHANGE_WIFI_MULTICAST_STATE` for the explicit multicast-lock path. Do not add broad permissions to the production manifest unless the production adapter actually needs them.
- Android 17 (API 37) introduces enforced local-network protections for apps targeting API 37+. Before raising NeaRer's target SDK to 37, add and test the new `ACCESS_LOCAL_NETWORK` runtime-permission path or use an appropriate system-mediated service picker for a narrow discovery flow. Do not add that permission now merely because the future API exists: the current Android app targets API 35, and permission behavior must be gated by the target SDK and OS version.

## Wire and trust requirements

- Bonjour names, advertised IDs, IP addresses, and ports are discovery hints only.
- Complete the NeaRer v3 authenticated handshake before showing a peer as trusted or allowing chat/file payloads.
- Require explicit first-contact approval and compare the same six-digit verification code on both devices.
- Reject signing-key or recipient-key changes unless a separately reviewed recovery/re-pairing flow authorizes them.
- Reuse the shared versioned codecs and golden vectors. Do not create a second identity format, plaintext fallback, or separate Android message database.
- File transfers must be metadata-first, user-approved, bounded, back-pressured, checkpointed, digest-verified, and finalized atomically.
- A transport disconnect must not be reported as a successful transfer. Persistent resume must verify the stored prefix digest and source identity before continuing.

## Test matrix before production integration

| Test | Required evidence |
|---|---|
| Android ↔ Android | Existing production behavior remains unchanged |
| iPhone ↔ iPhone | Two physical iPhones discover, approve, exchange encrypted messages, and transfer a verified file |
| Android ↔ iPhone | Both connection directions tested with at least two Android vendors and multiple iOS versions |
| No internet | Repeat each supported local path with WAN access disabled |
| Permission denied | Friendly recovery instructions; no crash or endless scan |
| Network changes | Wi-Fi loss, hotspot switch, app background/foreground, and peer disappearance recover safely |
| Transfer interruption | Kill/restart either app, verify durable checkpoint and safe resume or clean restart |
| Integrity | Tampered chunk, wrong peer, wrong ACK, truncated stream, duplicate chunk, and digest mismatch are rejected |
| Performance | Repeated real-device runs at several file sizes; report median and range, not a single peak |

## Primary technical references

- Apple TN3151, choosing networking APIs: https://developer.apple.com/documentation/technotes/tn3151-choosing-the-right-networking-api
- Apple TN3179, local-network privacy: https://developer.apple.com/documentation/technotes/tn3179-understanding-local-network-privacy
- Apple Wi-Fi Aware: https://developer.apple.com/documentation/WiFiAware
- Android local-network permission / Android 17 migration: https://developer.android.com/privacy-and-security/local-network-permission
- Android NSD / multicast behavior: https://developer.android.com/reference/android/net/nsd/NsdManager
- Google Nearby Connections iOS implementation matrix: https://github.com/google/nearby/blob/main/connections/README.md

## Current implementation boundary

The LAN/TCP file stream in PR #291 is still an isolated adapter. It is not connected to the production Nearby Connections/mesh route or HyperTransfer UI. Process-death resume is not implemented in that adapter. Do not merge it or describe NeaRer as complete on iPhone until the relevant CI checks pass, the adapter is integrated behind a reviewed transport-selection layer, and physical Android/iPhone tests succeed.
