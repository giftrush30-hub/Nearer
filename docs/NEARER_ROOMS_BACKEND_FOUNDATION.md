# NeaRer Rooms — Supabase backend foundation

**Project:** GiftRush (`pyajonhdhrmxcfrngqsx`)  
**Database:** PostgreSQL 17  
**Applied migrations:** `nearer_rooms_foundation_v1`, `nearer_rooms_private_data_separation`

## Additive database work

The first migration added 18 Rooms tables without altering existing GiftRush tables or payment functions:

- `nearer_rooms`, `nearer_room_locations`, `nearer_room_memberships`, `nearer_room_messages`
- `nearer_room_organisations`, `nearer_room_verification_documents`
- `nearer_room_live_sessions`, `nearer_room_events`, `nearer_room_campaigns`
- `nearer_room_payments`, `nearer_room_star_wallets`, `nearer_room_star_ledger`
- `nearer_room_opportunities`, `nearer_room_reports`, `nearer_room_follows`
- `nearer_room_saved_items`, `nearer_room_admin_invites`, `nearer_room_audit_events`

The location starter hierarchy is Nigeria → Lagos → 20 LGAs, with Ikotun nested under Alimosho. It is intentionally a starter seed; other states, countries, cities, neighbourhoods and campuses must be imported from validated datasets.

## Security verification

- RLS is enabled on every Rooms table.
- Client grants are read-only. No direct client INSERT/UPDATE/DELETE policies were created.
- Writes, room creation, joining, role changes, verification decisions, payment fulfilment, Stars and moderation actions must be exposed through authenticated server-side functions.
- Private verification files and internal review notes are not public.
- Payment, legal identity, promotion budget and live-provider identifiers are separated from public directory/session rows in the private-data migration.
- Audit events have no client read policy.
- The service role is reserved for trusted server-side functions; it must never be included in the Android app.

## Public/private data boundaries

The public directory contains only approved organisation identity fields. Legal name, owner identity, registration payment status and review notes are in `nearer_room_organisation_private`.

Campaign placement and measured delivery are separate from campaign owner, budget and internal approval details in `nearer_room_campaign_private`.

Public live-session state is separate from SFU provider keys, host identity and provider metadata in `nearer_room_live_session_private`.

Verification document storage paths and reviewer notes are server-only. A future application-status API should return only safe status information to the applicant; it must not return storage paths or internal review notes.

## Not yet implemented

- Edge Functions for create/join/leave room, room messaging, role/invite management, reports, verification workflow, payment initialize/verify/webhook fulfilment, Stars ledger, promotion campaigns and live-media token issuance.
- Private Storage bucket and tightly scoped upload/signing workflow for verification documents.
- Complete international/Nigerian location dataset.
- Android Rooms API and connected UI.
- LiveKit/SFU provider selection and load/cost tests.

## Payment integration guardrail

The existing `giftrush-payment` Edge Function currently supports only `GENERAL_ACCESS`, `MARKETPLACE` and `SKILLS_SERVICES`, and calls `complete_giftrush_payment`. Do not reuse those plan keys for Rooms. Add explicit Rooms payment purposes and idempotent fulfilment without changing current GiftRush membership or marketplace billing. Paystack secret keys remain server-side.
