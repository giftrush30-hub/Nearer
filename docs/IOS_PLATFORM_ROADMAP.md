# NeaRer iOS Platform Roadmap

**Status:** Architecture and delivery contract; not an iOS release claim  
**Target:** A downloadable native iPhone edition that interoperates with the Android edition  
**Current Android baseline:** Preserve the existing Kotlin/Jetpack Compose application and its release path

## Product commitment

NeaRer is one product across Android and iPhone. The iPhone edition must not be a reduced web wrapper, and iOS work must not destabilize or delay Android delivery. Both editions should share identity rules, wire formats, security expectations, product language, and user-visible concepts where technically appropriate. Each platform may use its native UI and OS integrations.

## Non-negotiable engineering boundaries

1. **Protect Android production code.** Do not replace the Android app, migrate its UI framework, or rewrite working Android departments merely to obtain iOS support.
2. **Share contracts, not platform assumptions.** Keep interoperable protocol specifications, canonical encodings, golden test vectors, and product/domain rules platform-neutral. Keep camera, media, storage, background execution, discovery, and UI behind platform-specific adapters.
3. **No cloud dependency for the offline MVP.** iOS support must not introduce Firebase, Supabase, Vercel, or another hosted backend as a requirement for local messaging or local file transfer.
4. **Security before discovery convenience.** Bonjour names, endpoint IDs, IP addresses, and nearby-device labels are discovery hints, never proof of identity. Require authenticated handshakes, explicit first-contact approval, authenticated encryption, bounded frames, and verified transfer completion.
5. **No feature-parity theatre.** Mark a feature as supported only after it works on real devices on both platforms. Where Apple or Android imposes different behaviour, explain it plainly and provide a safe alternative.
6. **No premature merge or release.** Draft work stays isolated until exact-head CI passes, changes are reviewed, and affected Android regressions are checked. Physical-device tests are required before claiming mixed-device offline operation.

## Recommended architecture

- **Android app:** Existing Kotlin + Jetpack Compose application remains the Android product and source of truth for its current working features.
- **iOS app:** Native Swift + SwiftUI application, using Apple's supported frameworks and native lifecycle, permissions, storage, and distribution mechanisms.
- **Shared interoperability layer:** Versioned specifications and golden vectors for NeaRer IDs, handshake transcripts, signatures, key derivation, encrypted message envelopes, transfer manifests, stream metadata, chunk framing, acknowledgements, and resume semantics.
- **Platform adapters:** Separate implementations for local-network discovery, sockets, Wi-Fi peer connectivity, file pickers, media access, secure key storage, notifications, and background work.
- **Compatibility gates:** Both Kotlin and Swift must pass the same cross-platform golden vectors. Protocol changes require explicit versioning and backwards-compatibility tests.

Do not introduce Kotlin Multiplatform or a wholesale shared UI framework solely to share a small set of protocols. Revisit shared application logic only when measured duplication justifies the migration cost and Android stability can be protected.

## Offline connectivity reality

The first broad Android-to-iPhone local route should be standard TCP over the same reachable local Wi-Fi network or a user-enabled hotspot, with a shared Bonjour/mDNS service contract and authenticated NeaRer handshake. This can work without internet when both devices are on the same local network, subject to network configuration and permissions.

Apple's peer-to-peer Wi-Fi facilities are useful for iPhone-to-iPhone paths but must not be presented as a guaranteed Android interoperability protocol. Wi-Fi Aware support, OS versions, device eligibility, entitlements, and cross-platform behaviour must be validated separately. iOS cannot silently enable Personal Hotspot or force-join arbitrary Wi-Fi networks. Bluetooth and other radio paths require their own feasibility and interoperability tests.

## Delivery phases

### Phase 0 — Protect and map the existing Android app
- Record the current Android mainline baseline and its CI.
- Inventory Android-only APIs by department.
- Define protocol ownership and versioning.
- Keep all iOS work in isolated branches until reviewed.

### Phase 1 — iOS foundation
- Native SwiftUI app shell and onboarding/profile flow.
- Device-local identity and secure Keychain key storage.
- Permission and local-network privacy explanations.
- Swift package for shared wire formats and cryptographic protocol implementation.
- MacOS Swift unit tests and unsigned iOS Simulator build in CI.

### Phase 2 — Secure nearby messaging
- Android/iOS golden-vector agreement for handshake and message envelopes.
- Authenticated first-contact approval and persistent peer trust.
- Direct one-to-one text messaging over a tested local route.
- Encrypted local message storage, retry/outbox, delivery acknowledgements, and clear connection state.
- Physical iPhone-to-iPhone and Android-to-iPhone tests before public claims.

### Phase 3 — Cross-platform Share
- Explicit receiver approval before file bytes are sent.
- Bounded streaming, backpressure, durable checkpoints, resume recovery, SHA-256 verification, and atomic finalization.
- File-provider integration appropriate to each OS.
- Test small, large, interrupted, resumed, low-storage, duplicate-name, and malicious-path cases on physical devices.

### Phase 4 — Department-by-department iOS expansion
Assess Studio, Library, Movies, Games, Scanner, Business, Wallet, and other departments individually. Some features will have native equivalents; some require redesigned workflows; some may be Android-only where platform APIs or feasibility do not permit a safe equivalent. Do not port every department before the core iOS app is stable.

### Phase 5 — Beta and store release
- TestFlight distribution and feedback.
- Apple Developer signing, provisioning, privacy disclosures, app icons, screenshots, support details, and App Store review preparation.
- Google Play and Android release remain independent and continue normally.
- Publish a supported iOS version floor only after checking the oldest intended iPhone devices and the frameworks actually required.

## Required validation matrix

| Area | Automated gate | Physical-device gate |
|---|---|---|
| Protocols | Swift + Kotlin golden vectors | Android/iPhone exchange |
| Identity/security | Signature, transcript, replay, expiry, key-binding tests | First-contact approval and reconnect |
| Messaging | Codec, storage, retry and ACK tests | iPhone↔iPhone and Android↔iPhone |
| Share | Chunk, bounds, resume, digest and path tests | Interrupted and resumed transfers |
| Privacy | Permission/plist/manifest checks | Local-network permission and denial flows |
| Reliability | CI build and regression suite | Background/foreground, battery, thermal and storage behaviour |
| Release | Unsigned simulator build and package tests | Signed TestFlight build and supported-device testing |

## Existing iOS work discovered

- PR #288, **Start native iPhone compatibility with shared NeaRer wire codecs**, contains an isolated SwiftUI shell, Swift wire/crypto code, Kotlin/Swift golden vectors, and a Bonjour/TCP adapter. It is draft work, not merged or device-validated.
- PR #291, **Add bounded cross-platform HyperTransfer LAN streaming**, builds on that foundation with chunked streaming and staged receive logic. It is draft work, not integrated into the production Share UI, and not device-validated.
- These branches must be reconciled with current `main` before integration. Their age, CI state, security review, and platform behaviour must be rechecked. Do not merge either branch just because it contains substantial code.

## Definition of an iOS-ready NeaRer release

An iOS release is ready only when the signed app installs through TestFlight/App Store distribution, onboarding and local identity work, core messaging works on supported devices, Android/iPhone messaging and file transfer pass physical-device tests, data remains local where promised, permissions and privacy disclosures are accurate, and the release passes Apple's review. An unsigned simulator build alone is not an iPhone release.
