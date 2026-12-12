# Batch 4 — NeaRer Dataless Flash: coordinated audit and completion plan

Status: Batch 4 implementation is under review in PR #682. The branch adds the existing FlashActivity to Home, registers its call-screening receiver and burst finalizer, and hardens burst completion. It is not merged or physically validated yet. No APK has been built.

## Critical finding: Flash already exists in the repository

The current `main` branch contains Flash source components:
- `FlashActivity.kt`: a dedicated Flash screen with ten preset phrases and a manual dialler-based sender flow.
- `FlashCallScreeningService.kt`: a call-screening receiver that matches one locally saved trusted sender number, silences matching calls, counts calls in a two-minute window, and displays a preset notification.
- `FlashSignalPattern.kt`: a separate interval-pattern codec with four named patterns.
- `FlashTextFrameCodec.kt`: a standalone custom-text framing codec (up to 160 UTF-8 bytes) that does not provide an end-to-end carrier transport.
- Batch 4 adds `FlashBurstPolicy` and an internal alarm-backed finalizer so a completed preset is notified only after the quiet window, rather than showing misleading intermediate phrases after each incoming signal.
- JVM tests for the interval-pattern and text-frame codecs.
- Existing product documents: `docs/NEARER_FLASH.md` and `docs/NEARER_FLASH_CHAT_IMPLEMENTATION.md`.

**Wiring update:** PR #682 adds one Home-level Flash card below the Home Online/Offline control, routes it to the existing `FlashActivity`, and registers the activity, internal burst finalizer, and opt-in call-screening service. Until the PR is merged and a new APK is installed, this is not visible in the running phone app.

This means Batch 4 must not create another Flash screen, another Flash inbox, or a second protocol. First reconcile the existing components and identify the smallest correct integration.

## Non-negotiable product coordination rules

1. **No Flash button in Chats.** Do not add a button beside Send, voice notes, attachments, in the conversation header, or beside the Nearby/Online switch.
2. Do not add a second inbox, second contact list, second composer, second Nearby/Online switch, or another always-visible Chats toolbar.
3. Keep the existing Nearby/Online switch at the top of Chats and preserve the unified inbox.
4. Keep Nearby and GiftRush Online as distinct delivery transports behind the same conversation experience. Never imply that one transport delivered a message through the other.
5. Preserve one intentional Flash entry point if the existing Home-level entry is confirmed. Do not add another top-level tab or duplicate entry point.
6. Do not request default dialer, call-screening, contacts, SMS, or other sensitive roles/permissions without a clear feature need, a complete user-facing explanation, and explicit user approval.
7. No AI and no APK build in this batch. Keep the single approved Home entry; do not add another Flash screen, tab, inbox, or Chats control.

## What “dataless” can honestly mean

Flash's existing concept is not Nearby chat and not ordinary internet chat. It is **long-distance preset signalling over cellular voice-call events**:
- It does not require mobile data.
- It does require cellular voice coverage and a working voice-call path on both lines.
- The sender's calls may incur airtime charges. Do not advertise it as free or universally compatible.
- It is currently a preset-phrase concept, not free-form chat. A missed call does not carry arbitrary text.

Nearby Connections is a separate local route: Google documents that it can discover devices and exchange data without Internet access using Bluetooth/BLE/Wi-Fi. That is useful for Nearby chat, but it does not extend a Flash signal to a distant phone.

USSD is not a drop-in person-to-person asynchronous chat transport. It is a carrier session with a service endpoint, not a substitute for the existing inbox/outbox.

Never promise “send anywhere for free with no network”. For a remote recipient, Flash still needs a working cellular voice route. For a nearby recipient, use the existing authenticated Nearby messaging path.

## Existing Flash protocol and known gaps

### Current wired candidate: count-based preset signalling
The existing `FlashActivity` presents ten preset phrases. The sender opens Android's system dialler for each signal and manually places/ends calls. The receiver's call-screening service silences and counts every incoming call from one trusted number inside a two-minute window, then maps the count 1–10 to a phrase. It cannot distinguish a normal call from a Flash signal sent by that same number; use a dedicated Flash sender number, not an everyday calling number.

Important consequences:
- This is a count protocol, not a free-form text transport.
- The sender opens the system dialler and asks the user to confirm after returning. Android does not verify that the call was actually placed or completed, so the confirmation is a user assertion, not delivery proof.
- The previous receiver published a notification after each call count, so intermediate counts could temporarily show a different phrase before the final intended count arrived. The Batch 4 reliability branch changes this to one notification after a quiet-window finalizer runs; the finalizer rechecks the persisted timestamp before publishing so a newly received call cannot be finalized as an old burst.
- Message boundaries depend on the two-minute quiet window; sending another phrase too early can merge it with the previous burst.
- The sender's manual flow and receiver's call-screening event source have not yet been proven together on physical devices and Nigerian carriers.

### Separate, not-yet-integrated candidates
- `FlashSignalPattern` decodes timed call-gap patterns (PING, COME, URGENT, CALL_ME), but the current `FlashCallScreeningService` count-based receiver does not use this codec. Do not mix the two protocols.
- `FlashTextFrameCodec` encodes custom text into checksum-protected frames, but its own documentation says a separate carrier signalling transport must deliver each frame. The missed-call count receiver does not transmit these frames. Do not expose custom text or imply that the codec is already a working message transport.
- `NEARER_FLASH_CHAT_IMPLEMENTATION.md` describes a future default-dialer/InCallService route for automatic call placement and hang-up. That is a larger role request and is not implemented by the current manual ACTION_DIAL sender. Do not request the default phone-app role until a complete dial pad, incoming/ongoing call handling, and normal/emergency call compatibility are implemented and tested.

## Feasibility evidence

- Google Nearby Connections supports peer discovery and data exchange without Internet access: https://developers.google.com/nearby/connections/overview
- Android documents nearby Wi-Fi P2P communication without an access point or Internet connection: https://developer.android.com/develop/connectivity/wifi
- The Nigerian Communications Commission's VAS aggregator framework describes personal one-to-one SMS as requiring a valid sender numeric MSISDN identity and a duly registered SIM; operators use source/destination identity for routing and credit checks: https://www.ncc.gov.ng/sites/default/files/2024-11/Documents/Licensing-Framework_For_VAS_Aggregator.pdf
- NCC material describes USSD as a network session/service, and CBN material distinguishes it from SMS store-and-forward messaging: https://www.ncc.gov.ng/sites/default/files/2024-11/Documents/Legal-Determination_USSD_Pricing_Amended.pdf and https://www.cbn.gov.ng/Out/2020/FMD/CBN%20Rule%20Book%20Volume%201.pdf
- NCC consumer guidance treats SMS delivery and network availability as operator service-quality matters: https://consumer.ncc.gov.ng/articles

These sources establish technical categories and constraints, not a commercial agreement with any Nigerian mobile operator or proof that a missed-call sequence is free.

## Coordinated architecture boundaries

- **Nearby:** reuse the existing authenticated Nearby connection, stable peer identity, first-contact approval, block policy, shared messaging gateway, and durable outbox. Do not build a parallel Nearby Flash messenger.
- **Flash:** keep the cellular-call signalling concept isolated from Nearby and GiftRush Online. Its delivery states must describe call-signal progress, not claim the recipient read a chat message.
- **GiftRush Online:** continue to use the existing authenticated GiftRush API. Never call an internet-backed message dataless.
- **Chats:** remain the unified inbox and familiar WhatsApp-style conversation experience. No new Flash action or extra control is added to the composer/header as part of Batch 4.
- **Home:** verify the current Flash entry point before changing anything. If there is already one Home-level entry, preserve it; do not add a duplicate.

## Batch 4 work sequence

1. **Wiring audit:** prove how the Home entry opens FlashActivity; inspect manifest declarations, call-screening role request, permissions, service lifecycle, and all existing Flash references.
2. **Protocol reconciliation:** choose one receiver/sender protocol. The current ten-count preset flow is the baseline candidate because it is the path wired into FlashActivity and FlashCallScreeningService. Treat interval patterns and text frames as experimental utilities until an end-to-end transport exists.
3. **Reliability fixes:** address premature intermediate notifications, sender step truthfulness, burst boundary/reset behavior, duplicate events, timeout, and interrupted/partial bursts. Keep changes inside Flash-specific components.
4. **Privacy and safety review:** trusted sender normalization, opt-in/out, ordinary-call behaviour, unknown callers, emergency wording, notifications, contacts permission necessity, dual-SIM and call-screening role behavior.
5. **Physical-device pilot:** two real Android phones, mobile data disabled, cellular voice service enabled; test one through ten preset signals, partial bursts, retry, call waiting, locked/background states, and both trusted/unknown callers.
6. **Carrier validation:** test actual airtime deductions and reliability across Nigerian networks before any price or compatibility claim.
7. **Product design review:** only after the transport is proven, decide whether Flash remains a separate focused Home-level utility or later becomes a carefully integrated delivery choice. Do not add a Chats button without a coordinated full-screen design review.

## Acceptance gates

- No new Flash button or persistent control appears in Chats.
- Existing Nearby/Online switch remains visible at the top of Chats.
- Unified inbox, shared composer, and Nearby/Online routing are unchanged by Flash work.
- Exactly one Flash entry point; no duplicate screen or competing protocol.
- Sender UI does not claim a call was sent merely because the dialler was opened.
- Receiver does not announce a final phrase before a burst is complete.
- Partial, duplicate, out-of-order, expired, and interrupted signal sequences are handled safely.
- Only explicitly trusted sender calls are interpreted as Flash; all other calls continue through normal handling. Because the receiver cannot distinguish an ordinary call from a Flash signal when both come from the same number, the trusted sender must be a dedicated Flash number; otherwise ordinary calls from that number will also be silenced and counted.
- No “free”, “guaranteed”, or “works on every network” claims without measured evidence.
- Android source validation and Messaging JVM tests + manifest validation must pass before merge.
- Physical-device testing is mandatory; no emulator-only acceptance.
- No APK build unless explicitly requested by the user.

## Open audit questions

- Is FlashActivity currently reachable from the Home screen on main, and is there exactly one entry point?
- Are call-screening service and required role/permissions correctly declared in the manifest for the supported Android versions?
- How are receiver notifications finalized after the quiet period without producing false intermediate phrases?
- How does sender progress reflect a real call attempt rather than merely opening ACTION_DIAL?
- Does the current burst protocol distinguish retries from a new message robustly?
- Which existing tests and Android source workflows cover Flash, and what remains untested on actual devices?

Batch 4 is an existing-feature reliability and coordination project. The goal is to make the current Flash concept dependable and honest—not to add more buttons or another messaging department.
