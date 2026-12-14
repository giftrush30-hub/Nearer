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
- The erroneous temporary restriction on member-created rooms has been reversed in the feature branch. Android restores the Room Creator dashboard, secure Paystack checkout/verification flow and create-room form; backend creation requires active server-side entitlements.
- Shared Deno policy helpers and regression tests cover entitlement activation, single/multi-room limits, room-name validation and audience/location-level matching. The workflow now includes these tests.
- Added a service-role-only, SECURITY INVOKER database RPC that serializes room creation per owner with a transaction-scoped advisory lock, rechecks the room allowance atomically, and inserts the room plus OWNER membership in one transaction. The migration is committed to this feature branch only and has not been applied to production.
- Added feature-branch migrations for atomic paid room creation, accurate member-count maintenance and private room Broadcast/Presence RLS with a minimal database message-created Broadcast trigger. Added an Android private-channel client with member-JWT join, heartbeat, reconnect backoff, duplicate-safe message delivery and foreground-only lifecycle. These migrations are not applied to production; project-level private-channel settings, CI and physical-device validation remain pending.
- Fresh Android compile/unit-test and Deno workflow checks must complete on the final branch head before merge; no passing result for the final head has yet been observed.
- Additional neighbourhood/campus data and validated global state/province datasets remain.
- Complete media SFU architecture, low-data and large-room load tests.
- Add payment/webhook replay tests and storage upload/review tests.
- Add endpoint-level integration tests proving create_room rejects users without active entitlements, enforces ownership counts under concurrent requests, validates location selection and assigns OWNER atomically.
- Validate the private Realtime migration and Android subscription end-to-end against a non-production Supabase branch, then confirm foreground/background reconnect and message delivery on physical devices. Presence/online-member UI remains a separate follow-on.
