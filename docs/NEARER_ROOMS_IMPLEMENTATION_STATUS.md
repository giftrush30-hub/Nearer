# NeaRer Rooms — implementation status

Updated: 14 December 2026

## Current workstream

- Branch: `feature/nearer-rooms-foundation-2026-12-14`
- Pull request: https://github.com/giftrush30-hub/Nearer/pull/775
- Main remains unchanged.

## Delivered in this workstream

- Full Rooms product and architecture blueprint.
- Pure Kotlin room policy/domain model and JVM tests.
- 24 additive Supabase Rooms tables with RLS and read-only client access.
- Private separation for organisation legal identity, campaign spend, live-provider references and verification review notes.
- Location directory: 236 country/area entries, 37 Nigerian first-level units (36 states + FCT), 774 LGAs and Ikotun under Alimosho → Lagos → Nigeria.
- 1,099 pre-created public rooms: 40 topic communities, 10 language rooms, one campus room and 1,048 country/state/LGA/neighbourhood rooms.
- Location search, parent-child navigation and place-aware directory filtering.
- Room product/entitlement catalogue (all products inactive pending pricing approval).
- Membership-count trigger, idempotent server-only payment completion RPC and atomic ownership-transfer RPC.
- Authenticated `nearer-rooms` Edge Function, including paid Premium Admin and location/scope validation.
- Existing Paystack webhook extended to process Rooms references without changing the existing GiftRush subscription branch.
- Android Home entry, premium Rooms discovery screen, authenticated function client, directory/Places/organisation/live/events/opportunities/My Rooms reads, join, text messaging, location-specific room creation form and cross-links to Chats/Share/Games.

## Deliberately not enabled yet

- No live voice/video media provider; LiveKit is still under cost/latency evaluation.
- No room creator/official registration/promotion/Stars product is active; prices remain zero and inactive.
- No public official church/brand identity until documents are submitted, reviewed and payment verified.
- No creator cash withdrawal.
- No APK/AAB build and no merge to main.

## Quality gates still in progress

- Android compile, JVM tests, manifest checks and instrumentation source compilation.
- Fix any compile/test issues before merging.
- Add more neighbourhoods/campuses and validated global state/province datasets.
- Complete document upload UI and review console.
- Complete media SFU architecture and physical-device low-data tests.
- Add payment and webhook replay tests.
