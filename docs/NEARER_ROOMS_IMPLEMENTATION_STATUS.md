# NeaRer Rooms — implementation status

Updated: 14 December 2026

## Current workstream

- Branch: `feature/nearer-rooms-foundation-2026-12-14`
- Pull request: https://github.com/giftrush30-hub/Nearer/pull/775
- Main remains unchanged.

## Delivered in this workstream

- Full Rooms product and media architecture blueprint.
- 24 additive Supabase Rooms tables with RLS and read-only client access.
- Private separation for organisation legal identity, document paths/review notes, campaign spend, live-provider references and audit records.
- Location directory: 236 country/area entries, 37 Nigerian first-level units (36 states + FCT), 774 LGAs and 111 curated Lagos neighbourhoods.
- 1,209 permanent public rooms: 40 topic communities, 10 language rooms, one campus room and 1,158 country/state/LGA/neighbourhood rooms.
- Location search, parent-child navigation and place-aware room filtering.
- Public room creation is platform-managed only; member-created room endpoints and UI are disabled. Verified organisation rooms are provisioned only after founder review and confirmed registration payment.
- Premium Admin entitlement gates remain for authorised official-room administrators; all prices/products remain inactive pending owner approval.
- Existing Paystack webhook extended for Rooms references while preserving GiftRush payments.
- Founder-only organisation verification workflow reuses existing GiftRush founder identity fields.
- Private document upload links, PDF/JPG/PNG upload flow, applicant status screen, founder review queue and official room activation RPC.
- Android Home entry, Rooms discovery, Places, join/text, My Rooms, My Organisations, founder-only Verification Desk and cross-links to Chats/Share/Games.

## Deliberately not enabled yet

- No live voice/video provider; LiveKit is still under cost/latency evaluation.
- No room creator/official registration/promotion/Stars product is active; prices remain zero and inactive.
- No creator cash withdrawal.
- No APK/AAB build and no merge to main.

## Quality gates

- Earlier Rooms checkpoint: Android compile and JVM unit tests passed; instrumentation source compilation and manifest validation passed.
- The Rooms screen and backend were updated to remove member-created public rooms and enforce the platform-managed directory model. A focused unit-test update now asserts that paid entitlements cannot enable member room creation.
- The previously recorded four Kotlin compile issues require a fresh CI run; no passing result for the latest branch head has yet been observed.
- Additional neighbourhood/campus data and validated global state/province datasets remain.
- Complete media SFU architecture, low-data and large-room load tests.
- Add payment/webhook replay tests and storage upload/review tests.
- Add backend regression tests proving the create_room action is rejected for every authenticated member and cannot bypass platform-managed room provisioning.
