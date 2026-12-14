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
- Permanent NeaRer-created public rooms coexist with paid member-created additional public rooms.
- Room Creator and Multi-Room entitlements are server-fulfilled from verified Paystack payments; creation checks entitlement and owned-room limits. Product prices remain zero/inactive pending owner approval.
- Official church/brand/institution identity remains a separate founder-reviewed verification and registration workflow.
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
- The erroneous temporary restriction on member-created rooms has been reversed in the feature branch. Android now restores the Room Creator dashboard, paid-plan checkout/verification flow and create-room form; backend creation again requires active server-side entitlements.
- Fresh Android compile/unit-test and backend regression checks are still required; no passing result for the latest branch head has yet been observed.
- Additional neighbourhood/campus data and validated global state/province datasets remain.
- Complete media SFU architecture, low-data and large-room load tests.
- Add payment/webhook replay tests and storage upload/review tests.
- Add backend regression tests proving create_room rejects users without active entitlements, enforces single/multi-room limits, validates local location selection and assigns OWNER atomically.
