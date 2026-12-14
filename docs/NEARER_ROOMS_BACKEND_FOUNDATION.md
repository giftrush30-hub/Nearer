# NeaRer Rooms — Supabase backend foundation

**Project:** GiftRush (`pyajonhdhrmxcfrngqsx`)  
**Database:** PostgreSQL 17  
**Applied migrations:**
- `20261214144914_nearer_rooms_foundation_v1`
- `20261214145016_nearer_rooms_private_data_separation`
- `20261214145340_nearer_rooms_entitlements_and_payment_ledger`
- `20261214145354_nearer_rooms_payment_fulfilment_hardening`
- `20261214150216_nearer_rooms_atomic_ownership_transfer`
- `20261214150444_nearer_rooms_nigeria_states_and_lgas`
- `20261214150525_nearer_rooms_normalize_legacy_lagos_lga_aliases`
- `20261214150736_nearer_rooms_global_country_directory`
- `20261214151415_nearer_rooms_seed_permanent_topic_language_and_place_rooms`

## Additive database work

The foundation added 18 Rooms tables, then four private data tables and two entitlement/product tables. All 24 new tables have RLS enabled. Existing GiftRush tables were not altered.

Core tables:
- `nearer_rooms`, `nearer_room_locations`, `nearer_room_memberships`, `nearer_room_messages`
- `nearer_room_organisations`, `nearer_room_verification_documents`
- `nearer_room_live_sessions`, `nearer_room_events`, `nearer_room_campaigns`
- `nearer_room_payments`, `nearer_room_star_wallets`, `nearer_room_star_ledger`
- `nearer_room_opportunities`, `nearer_room_reports`, `nearer_room_follows`
- `nearer_room_saved_items`, `nearer_room_admin_invites`, `nearer_room_audit_events`
- `nearer_room_products`, `nearer_room_entitlements`

Private server-only tables:
- `nearer_room_organisation_private`
- `nearer_room_campaign_private`
- `nearer_room_live_session_private`
- `nearer_room_verification_document_reviews`

## Location directory — database counts verified

Current live counts:
- **236 country/area entries** with unique two-letter codes, sourced from Natural Earth Admin 0 Countries v5.1.1. This is a country/area directory, not a claim that all 236 are sovereign states. Natural Earth data is public domain: https://www.naturalearthdata.com/downloads/50m-cultural-vectors/50m-admin-0-countries-2/
- **37 Nigerian first-level units** (36 states plus the Federal Capital Territory) and **774 LGAs**, sourced from Open Admin Data's Nigeria administrative-divisions dataset, CC BY 4.0, updated 2026-06-01: https://github.com/open-admin-data/nigeria-administrative-divisions
- **Ikotun** is curated under **Alimosho → Lagos → Nigeria**. The initial Lagos LGA records were reconciled against source spellings while preserving their UUIDs; legacy spellings are kept as aliases.

The API supports parent-child browsing, direct location search and place-aware room filtering. Selecting a country shows its own community plus immediate state/region communities; selecting a state shows its own room and immediate LGAs; selecting an LGA shows its own room and curated neighbourhood rooms. Ancestor rooms are also visible. This avoids dumping hundreds of descendant rooms into one screen.

Important limitation: only Ikotun is currently seeded as a neighbourhood. More Nigerian neighbourhoods, campuses, cities and other countries' state/province hierarchies must be added from vetted, source-tracked datasets. The UI must not pretend that every street or neighbourhood has been catalogued.

## Pre-created room catalogue

The database now contains **1,099 permanent public rooms**:
- 40 general platform communities across the agreed topic areas.
- 10 language rooms: English, Nigerian Pidgin, Yoruba, Igbo, Hausa, Tiv, Efik, Edo, French and Swahili.
- 1 campus community.
- 1,048 place communities: one for each indexed country/area, Nigerian state/FCT, LGA and curated neighbourhood.

These rooms are created and maintained by NeaRer, not ordinary members. A partial unique index enforces one location room per indexed place. The directory API hides the large location-room set from general discovery until a user selects a place.

Member-created public rooms remain a separate paid product. This preserves both original requirements: NeaRer pre-creates its permanent rooms, and approved members can additionally pay to create their own public rooms.

## Security boundaries

- RLS is enabled on all 24 Rooms tables.
- Client access is read-only. No direct client INSERT/UPDATE/DELETE policies exist.
- The client cannot read internal audit events, legal organisation identity, private document paths/reviewer notes, campaign spend/owner records or live-provider room keys.
- `nearer_room_products` is service-role only; prices and active flags are not client-controlled.
- `nearer_room_entitlements` is readable only by the owning user.
- Verification documents live in a private bucket and are accessed through short-lived signed upload links.
- All writes, role changes, payment fulfilment, verification decisions and moderation are server-side.
- The Supabase service-role key is never embedded in Android.
- Ownership transfer is performed by a service-role-only transaction that locks the room and both memberships, updates the room owner and membership roles atomically, and writes an audit event.

## Server functions deployed

### `nearer-rooms` (JWT required, version 9)

Implemented actions include:
- Authenticated directory, descendant-aware location browse/search, organisation, live, event, opportunity and personal-room reads.
- Free public join and leave.
- Paid-entitlement-gated member room creation, including validation that the selected place matches the requested audience scope.
- Premium administrator invitations: accepting an ADMIN role requires an active Premium Admin entitlement; the room OWNER remains the owner-level administrator. Moderator roles remain separate from paid ADMIN privileges.
- Admin room list includes rooms where the caller is an active owner, admin or moderator.
- Text messages with membership checks and rate limiting.
- Reports, moderator actions, admin invitations and atomic ownership transfer.
- Organisation application and private verification-document upload-link generation.
- Event and opportunity submission.
- Promotion campaign application.
- Server-priced Paystack payment initialization and transaction verification.
- Explicit response that live-media tokens are unavailable until the SFU is configured.

The function uses the existing Supabase user session and service role only server-side. It validates the caller before any service-role operation.

### Existing `giftrush-paystack-webhook` (version 5)

The existing webhook now routes references found in `nearer_room_payments` through the Rooms completion RPC, while retaining the original GiftRush `payment_transactions` flow. It verifies Paystack's HMAC signature, re-verifies the transaction with Paystack, checks amount/currency/transaction ID and payment metadata, then invokes idempotent fulfilment. Existing GiftRush plan processing remains in place.

The separate standalone Rooms webhook endpoint is not the configured endpoint. The existing configured GiftRush webhook is the one extended to handle both ledgers. Do not change the Paystack dashboard webhook URL.

## Payment and pricing state

The product catalogue contains starter product definitions for:
- Single-room creation.
- Multi-room creation.
- Premium administration.
- Official organisation registration.
- Local and national promotion.
- NeaRer Stars packs.

All are deliberately `active=false` with zero price until the owner approves commercial pricing. No user can purchase these products or create a paid room until prices are configured and product activation is approved.

`complete_nearer_room_payment` is a SECURITY DEFINER RPC with a fixed search path and execute permission restricted to `service_role`. It checks reference, user, provider transaction ID, amount and currency; it is idempotent. It fulfils room entitlements, official registration payment status, approved promotion payment and Stars ledger credits. Event ticket fulfilment and creator withdrawals remain disabled.

## Android integration currently on the feature branch

- Home now has a Rooms entry.
- A premium navy/gold Rooms discovery screen connects to the authenticated Edge Function.
- It presents Discover, Places, Churches, Organisations, Live, Events, Opportunities and My Rooms.
- Places supports country/area → state/region → LGA → neighbourhood browsing, plus direct global location search.
- Public room join and text conversation actions are wired.
- The room screen links back into existing Chats, Share and Games.
- Room creation form is wired to the paid-entitlement gate and requires a location when a local/state/country scope is selected.
- Organisation application form is wired; document upload UI and verification admin console are still pending.
- The screen clearly states that live voice/video is not connected yet; it does not fabricate live sessions or audience counts.
- Online mode and an authenticated GiftRush session are required. Offline Nearby Chats/Share remain separate.
- No media SDK dependency or APK build has been added.

## Remaining work

1. Curate and import more Nigerian neighbourhoods/campuses, and add validated state/province hierarchies for other countries.
2. Add private document upload UI, upload confirmation and staff verification/review console.
3. Implement room profile/avatar display, presence, voice replies, reactions, pinned messages and complete moderation controls.
4. Select and load-test a WebRTC SFU; LiveKit remains a candidate, not yet committed. Then implement low-data open audio.
5. Add verified church/brand live video broadcasting, schedule, audience chat, optional Q&A and replay rights.
6. Complete creator/admin dashboard, room recovery, promotion review, campaign analytics and ad labels.
7. Configure prices only after owner approval; add payment/webhook replay tests and creator payout capability review.
8. Connect room share actions to actual Share payloads and game challenge invitations to Classic Ludo.
9. Run JVM tests, lint review, RLS tests, payment idempotency tests and physical-device acceptance. No APK is built in this phase.
