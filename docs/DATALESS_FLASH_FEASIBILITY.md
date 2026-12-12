# Batch 4 — NeaRer Dataless Flash: feasibility and architecture

Status: discovery/design phase. No production feature or UI has been added.

## Non-negotiable product coordination rules

1. Do not add Flash buttons beside the Chats composer, Send action, voice-note action, attachment action, or conversation header.
2. Do not add a second inbox, second contact list, second Nearby/Online switch, or another always-visible Chats toolbar.
3. Keep the existing Nearby/Online switch at the top of Chats and preserve the unified inbox.
4. Keep Nearby and GiftRush Online as distinct delivery transports behind the same conversation experience. Never imply that a message sent through one transport was delivered through the other.
5. A Flash capability must have one intentional product entry point and a focused flow. The exact placement is a product decision for a later design review; this batch must not invent a new top-level tab or clutter Chats.
6. Do not request SMS, call-log, accessibility, or other sensitive permissions as a shortcut. Do not send paid carrier messages without clear user consent and a visible cost/route explanation.
7. No AI, no APK build, no production UI changes in this discovery phase.

## What “dataless” can honestly mean

“Dataless” must be described by the transport actually used:

- **Nearby, no mobile data:** technically feasible for short text when both phones are close enough and both run NeaRer with the required radios/permissions enabled. Use the existing Nearby connection and identity foundation; it can exchange data without Internet access.
- **Remote, no mobile data:** not something an ordinary Android app can guarantee by itself. A phone still needs a carrier-provided messaging route (for example, SMS) or another operator-supported service. That route can incur airtime/SMS charges and depends on carrier coverage, provisioning, destination validity, and operator delivery.
- **Online, low-data:** a compact GiftRush-backed message can use mobile data, but it is not dataless. Keep this under the existing Online mode and its current account/authentication boundary.
- **USSD:** not a general-purpose asynchronous person-to-person chat transport. It is a carrier session with a service endpoint; it is not a drop-in replacement for an inbox or offline message queue.

Never promise “send anywhere for free with no network”. If the recipient is remote and the sender has no data, no carrier route, and no nearby peer path, delivery is impossible.

## Feasibility evidence

- Google Nearby Connections is documented as supporting peer discovery and data exchange without Internet connectivity, using Bluetooth/BLE/Wi-Fi technologies: https://developers.google.com/nearby/connections/overview
- Android documents Wi-Fi P2P and nearby-device communication without an access point or Internet connection: https://developer.android.com/develop/connectivity/wifi
- The Nigerian Communications Commission's VAS aggregator framework describes personal one-to-one SMS as requiring a valid sender numeric MSISDN identity and a duly registered SIM; operators use source/destination identity for routing and credit checks: https://www.ncc.gov.ng/sites/default/files/2024-11/Documents/Licensing-Framework_For_VAS_Aggregator.pdf
- NCC material describes USSD as a network session/service, and CBN material distinguishes it from SMS store-and-forward messaging: https://www.ncc.gov.ng/sites/default/files/2024-11/Documents/Legal-Determination_USSD_Pricing_Amended.pdf and https://www.cbn.gov.ng/Out/2020/FMD/CBN%20Rule%20Book%20Volume%201.pdf
- NCC consumer guidance explicitly treats SMS delivery and network availability as operator service-quality matters: https://consumer.ncc.gov.ng/articles

These sources establish technical categories and constraints, not a commercial agreement with any Nigerian mobile operator or SMS aggregator.

## Candidate transport model

### Route A — Nearby Flash (first prototype candidate)
- Reuse the existing NeaRer stable peer identity, authenticated connection handshake, first-contact approval, blocked-peer rules, and Nearby messaging gateway.
- Restrict the initial payload to short plain text and a small bounded metadata envelope.
- Persist in the existing local message/outbox model; retain original message ID and exact stable recipient across retries.
- Clearly show local states such as Queued, Sending, and Delivered only when the transport confirms them. Do not treat radio discovery or connection as message delivery.
- No new Chats controls. The prototype should exercise the existing Nearby message pathway and a separately reviewed entry point, not introduce a second composer.

### Route B — Carrier SMS Flash (research only; not approved for implementation)
Before any build, establish:
- Whether a Nigerian-licensed SMS aggregator/operator offers person-to-person delivery from a verified sender identity.
- Actual per-message pricing, destination restrictions, sender-ID rules, throughput, delivery receipts, expiry, and support for any special message class.
- Whether messages are ordinary SMS or a supported special display mode; do not assume Android devices display Class 0/flash SMS consistently.
- Regulatory, consent, privacy, anti-spam, and data-retention responsibilities.
- A user-visible cost confirmation and an explicit opt-in before any paid send.

Do not send SMS directly from the user's SIM or request broad SMS permissions as a prototype shortcut. No carrier integration is authorized by this document.

### Route C — GiftRush Online (existing route)
- Reuse the existing Online mode and authenticated GiftRush API.
- Do not bypass authentication or embed privileged Supabase credentials in the Android client.
- Do not relabel an Internet-backed message as dataless.

## Privacy and abuse controls

- Reuse the existing peer verification and block/approval policies for Nearby.
- Do not expose phone numbers, contacts, or location as a discovery prerequisite.
- No unsolicited broadcasts, mass-send mode, or hidden relay of private messages.
- Do not relay message content through third-party phones in this batch. Mesh forwarding would require a separate threat model, consent model, encryption design, and abuse controls.
- Apply payload size limits, rate limits, expiry, and duplicate suppression before any pilot.
- Do not log message bodies in diagnostics.

## Proposed staged work

1. **Feasibility (this document):** define what can and cannot be delivered without mobile data.
2. **Code audit:** map the existing Nearby gateway, stable IDs, outbox, delivery callbacks, persistence, and retry lifecycle. Identify reuse points; do not create parallel infrastructure.
3. **Protocol/policy prototype:** pure JVM policy tests for payload bounds, expiry, duplicate IDs, recipient pinning, retry states, and truthful delivery transitions. No new UI.
4. **Transport prototype:** only if the audit confirms a safe reuse path; run on physical Android devices with mobile data disabled and Wi-Fi/Bluetooth enabled.
5. **Product design review:** choose one entry point that does not add clutter to Chats. No implementation before review.
6. **Carrier feasibility gate:** independently validate commercial/regulatory feasibility before considering remote carrier delivery.

## Acceptance gates

- Existing Nearby/Online switch remains visible at the top of Chats.
- Existing unified inbox and current composer remain unchanged in the prototype phase.
- No new persistent buttons, tabs, header actions, or composer controls are introduced by Batch 4 discovery.
- No message is labelled Delivered without a positive transport delivery signal.
- Tests cover no-data nearby send, retry after disconnect, duplicate suppression, recipient identity pinning, expiry, and blocked-peer rejection.
- Physical-device testing is required; no emulator-only acceptance.
- Android source validation and Messaging JVM tests + manifest validation must pass before merge.
- No APK build unless explicitly requested by the user.

## Open questions for the engineering audit

- Which current gateway callback represents remote peer acknowledgement versus local socket write completion?
- Does the existing Nearby message envelope support message expiry and duplicate suppression end-to-end?
- Are queued Flash payloads distinguishable from normal chat messages without adding a second inbox or breaking the existing message history?
- What is the smallest safe payload and retention window for a first field test?
- Is a carrier SMS aggregator commercially and legally viable for this product, and what would the real per-message cost be?

Until these questions are answered, Batch 4 remains discovery and a controlled Nearby prototype—not a promise of free long-distance communication.
