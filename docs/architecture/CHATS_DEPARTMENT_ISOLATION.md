# NeaRer Chats Department Isolation Plan

**Status:** The first shared-gateway isolation layer is merged to `main`. This batch adds a typed Chats attachment request, a local inbox-preferences owner, favourite/mute controls, truthful local timestamps and muted/group notification handling. Full department coordinators, package boundaries and device validation remain in progress.
**Base:** `main` at the time this branch was created.
**Scope:** separate the Chats department from Share, Community, Games, Studio, Library and other product departments while retaining one shared nearby messaging/transfer infrastructure.

## Product rule

Chats owns the user-facing private messaging department. It must not own, duplicate, or privately embed the shared nearby transport or file-transfer engines. Other departments may request shared capabilities through stable contracts, but must not reach into Chats screens, local UI state, or private conversation policies.

## Source audit: current coupling observed on main

The following observations were verified against current-main source:

- `PremiumChatsScreen.kt` originally received both chat concerns and transfer concerns. This isolation branch removes transfer history, received-file listing, transfer progress/rates, pause/resume and cancellation state from its screen contract and removes the embedded transfer dashboard. Chats retains only attachment/voice-note entry callbacks, which still route through the existing shared file-send callback. The transfer centre and received-file browsing remain in Share.
- `NearbyConnectionsTransport.kt` is a shared transport implementation. Its listener and implementation expose both message events and file-transfer events, as well as authenticated peer and mesh-route information. It must remain shared infrastructure; do not clone it for Chats or Share.
- `NearbyTransportService.kt` owns the long-lived Nearby connection service and HyperTransfer TCP operations. This branch exposes `SharedMessagingGateway` and `SharedTransferGateway` from its binder. Both adapters delegate to the existing `NearbyConnectionsTransport` and introduce no second engine, store, retry policy, crypto implementation or wire format.
- `ShareHubScreen.kt` is a distinct Share UI, but its callbacks and state are supplied by the app-level coordinator. Keep its UI and app-sharing/OpenSend flows in Share; keep the underlying transfer engine shared.
- `MainActivity.kt` currently coordinates nearby discovery, connection state, chat readiness, message callbacks, transfer queues/progress, community synchronization and other department entry points. This is the main orchestration hotspot. Extracting all of it in one change would be high risk.
- Current source files are largely in `com.nearer.app`; file naming alone does not create an enforceable department boundary.

## Target ownership

| Area | Owner | Allowed dependencies |
|---|---|---|
| Chats screens, inbox, conversation composer, message actions, chat preferences, local chat projections | Chats | Chats domain contracts; shared Messaging API |
| Message encoding, encryption/session handling, durable outbox/inbox, acknowledgements, read receipts, authenticated peer delivery | Shared Messaging Core | Shared identity/security primitives; Nearby transport adapter |
| Nearby discovery, authenticated connections, peer identity handshake, mesh routing | Shared Nearby Core | Android Nearby/Wi-Fi Direct platform APIs |
| File payloads, HyperTransfer, resume journals, integrity checks, transfer receipts, speed telemetry | Shared Transfer Core | Shared Nearby Core; file/storage primitives |
| Share screens, file/app selection, OpenSend, File Centre entry points, transfer presentation | Share | Shared Transfer API; shared identity/nearby discovery contracts |
| Community group screens, membership, group tools and fan-out policy | Community | Shared Messaging API; shared identity/nearby delivery contracts |
| Games, Studio, Library and other departments | Their own departments | Only the shared contracts they need; never Chats UI internals |

## Intended dependency shape

```text
Chats UI ───────────────┐
Community ─────────────┼──> Shared Messaging API ──> Messaging Core
                       │                              │
Share UI ──────────────┼──> Shared Transfer API ──────┤
                       │                              v
Games / other features ┘                    Nearby Transport Service
                                                      │
                                     Nearby Connections / Wi-Fi Direct
```

The two shared gateway interfaces and service-binder adapters now exist on this branch. The diagram describes the intended ownership and allowed dependency direction; Chats/Share/Community coordinators and package boundaries are still to be extracted.

## Non-negotiable compatibility rules

1. Keep one Nearby connection service, one authenticated peer identity model, one message crypto/session implementation, one durable message outbox/inbox, and one transfer engine.
2. Do not change on-wire message, acknowledgement, identity, mesh, HyperTransfer offer, resume-journal or transfer-receipt formats as part of UI extraction unless a separately reviewed, backward-compatible protocol change is required.
3. Existing saved conversations, queued messages, read receipts, trusted peers, block lists, received files and transfer journals must remain readable after every stage. No preference-key or database migration may silently reset them.
4. Preserve authenticated sender/recipient checks, first-contact approval, block filtering, transfer approval, SHA-256 verification, resume validation and idempotent receipts at the shared-engine boundary.
5. Chats must not display Share's transfer dashboard inside its screen. Chats may attach a file through a small messaging-facing attachment contract; the shared transfer engine performs the payload work and returns a stable result/event.
6. Share must not depend on Chats navigation or chat-screen state. If Share sends a file into a conversation, it uses a neutral attachment hand-off contract with an explicit target conversation.
7. Community may use shared group-message delivery primitives, but its membership/roles/polls/events remain Community-owned. It must not call Chats UI functions.
8. Keep the offline-first behavior. No Firebase, Supabase, Vercel, hosted message broker or mandatory internet dependency is introduced.
9. Do not build or upload an APK during this development stage. Prefer focused JVM tests, manifest checks and no-APK Android compilation/validation.
10. Do not merge a broad mixed-department branch wholesale. Forward-port only reviewed ownership-safe slices onto current `main`.

## Staged extraction sequence

### Stage 0 — map and freeze contracts (this document)
- Inventory current ownership, callers, persisted keys, event flows and transport entry points.
- Identify all references from non-Chats departments into chat-specific UI/state and all transfer UI/state passed into Chats.
- Record the current on-wire and persistence compatibility constraints.

### Stage 1 — establish neutral shared contracts
- [x] Add `SharedTransferGateway` for single-file, bundle, multi-peer, pause, resume and cancellation operations.
- [x] Add `SharedMessagingGateway` for direct/mesh sends, durable peer delivery, peer identity lookups and receipt-aware fan-out.
- [x] Expose both gateways from the existing service binder.
- [x] Route app-level direct/mesh/group/game messaging and transfer operations through the corresponding gateway adapters.
- [x] Keep both adapters thin: they delegate to the existing `NearbyConnectionsTransport`; they own no transport state, protocol, storage, crypto or retry logic.
- [ ] Add focused contract/adapter tests proving the existing engines remain the sole delivery implementations. The typed Chats attachment request has pure JVM coverage; shared transport adapter coverage remains outstanding.

### Stage 2 — make Chats UI department-owned
- [x] Remove transfer dashboard/history/progress state from `PremiumChatsScreen` parameters and remove its embedded transfer dashboard/received-file/history presentation.
- [x] Keep in-chat attachment selection and voice-note sending as Chats actions routed through the existing app-level shared file-send callback.
- [x] Replace the untyped composer attachment callback with a typed neutral request that distinguishes file-picker attachments from voice notes; it still delegates to the existing app-wide send pipeline.
- Move inbox/conversation UI state and chat-specific preferences behind a Chats coordinator/repository.
- Preserve existing inbox and conversation behavior, including reply/edit/react/delete, read receipts, typing, voice notes and group/direct identity.

### Stage 3 — make Share independent
- Keep Share UI, file/app selection, OpenSend, incoming approval and transfer history within Share.
- Share consumes the same shared transfer API and nearby service; it must not create another transport or transfer manager.
- Validate multi-file, pause/resume, cancellation, incoming approval, app sharing and no-NeaRer receiver paths.

### Stage 4 — remove app-wide department coupling
- Replace direct MainActivity ownership of department-specific state with small department coordinators.
- MainActivity becomes a composition/navigation host and permission/lifecycle bridge, not the implementation home for every department.
- Community, Games, Studio, Library and future departments receive only the shared contracts they require.

### Stage 5 — enforce and verify boundaries
- Add package/module dependency checks so Chats cannot import Share/Studio/Library UI and those departments cannot import Chats UI.
- Run focused unit tests, all relevant JVM tests, Android manifest processing and no-APK compilation on the exact head.
- Review data migration and backward compatibility; leave real two-phone and physical-device validation explicitly outstanding until performed.

## Initial acceptance criteria

- Chats can be opened, used and tested without constructing Share UI state.
- Share can send/receive files without constructing Chats UI state.
- Both departments use the same authenticated Nearby service and same transfer implementation.
- A message attachment sent from Chats and a file sent from Share use the same transfer engine, with different presentation/entry points.
- Community group delivery continues to use shared message delivery without depending on Chats composables.
- Existing local data and wire compatibility are preserved.
- Dependency checks fail if a department imports another department's screen or private state.
- No APK is built until the owner explicitly authorizes it after development is complete.

## Current batch additions

- Chats attachments now cross a typed request boundary that records whether the user selected files or sent a voice note. The adapter only forwards normalized, unique URIs to the existing shared transfer pipeline.
- Inbox favourites and muted-conversation choices are stored locally by stable conversation ID. Existing pin, archive and read-through preference names are preserved.
- Inbox timestamps now show a local clock for today, `Yesterday`, a weekday for recent dates, and a short date for older messages. Non-US locales use a 24-hour clock.
- Muted conversations suppress private notifications. Valid six-digit group-message packets use a stable group notification key; control packets do not get grouped as group messages.
- Inbox route labels use `Nearby`, `Via others` and `Saved` rather than implying that a saved peer is currently online.

## Immediate implementation target

Move the remaining Chat message/inbox state and attachment orchestration into a dedicated Chats coordinator, then give Share its own coordinator. Do not move or duplicate the Nearby transport implementation. Add focused shared-gateway adapter tests and validate the existing send, receive, retry, cancellation and resume paths against the exact branch head before removing the remaining app-wide orchestration.
