# NeaRer Rooms — Supabase backend foundation

**Project:** GiftRush (`pyajonhdhrmxcfrngqsx`)  
**Database:** PostgreSQL 17

## Applied migrations
- `20261214144914_nearer_rooms_foundation_v1`
- `20261214145016_nearer_rooms_private_data_separation`
- `20261214145340_nearer_rooms_entitlements_and_payment_ledger`
- `20261214145354_nearer_rooms_payment_fulfilment_hardening`
- `20261214150216_nearer_rooms_atomic_ownership_transfer`
- `20261214150444_nearer_rooms_nigeria_states_and_lgas`
- `20261214150525_nearer_rooms_normalize_legacy_lagos_lga_aliases`
- `20261214150736_nearer_rooms_global_country_directory`
- `20261214151415_nearer_rooms_seed_permanent_topic_language_and_place_rooms`
- `20261214151945_nearer_rooms_founder_verification_and_official_room_activation`
- `20261214152715_nearer_rooms_seed_curated_lagos_neighbourhoods`

## Feature-branch migration pending release

- `20261214162000_nearer_rooms_atomic_member_room_creation.sql` adds a service-role-only, SECURITY INVOKER RPC. It serializes concurrent room-creation requests per owner, checks the configured entitlement allowance inside the transaction, and creates the room and OWNER membership atomically.
- `20261214162500_nearer_rooms_private_realtime_channels.sql` adds membership-scoped private room Broadcast/Presence RLS policies and a minimal message-created Broadcast trigger.
- `20261214163000_nearer_rooms_member_count_maintenance.sql` adds an invoker-security membership trigger and backfill so member_count stays accurate on join, leave, mute and ban changes.

All three new migrations are committed to the feature branch and have **not** been applied to production.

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

## Location directory

Live database counts:
- **236 country/area entries** from Natural Earth Admin 0 Countries v5.1.1. This is a country/area directory, not a claim that all 236 are sovereign states. Public-domain source: https://www.naturalearthdata.com/downloads/50m-cultural-vectors/50m-admin-0-countries-2/
- **37 Nigerian first-level units** (36 states plus FCT) and **774 LGAs** from Open Admin Data, CC BY 4.0, dataset updated 2026-06-01: https://github.com/open-admin-data/nigeria-administrative-divisions
- **111 curated Lagos neighbourhood/community locations** across all 20 LGAs, including Ikotun under Alimosho → Lagos → Nigeria. The 110 additional locality labels were cross-checked against Lagos LGA/LCDA and area guides; ambiguous boundary locations were intentionally excluded. References: https://cabans.ng/blog/guides/lagos-local-governments ; https://cabans.ng/blog/guides/areas-in-lagos-mainland ; https://cabans.ng/blog/guides/areas-in-ikeja ; https://cabans.ng/blog/guides/areas-in-lagos-island ; Lagos State LGA statistics: https://mepb.lagosstate.gov.ng/wp-content/uploads/sites/29/2022/02/LGA-Statistics-ver-2020.pdf

Total indexed place nodes: **1,158** (236 country/area + 37 state/FCT + 774 LGA + 111 neighbourhood/community nodes).

Neighbourhood labels are for community discovery, not legal or statutory boundary polygons. The source notes and URLs are stored in each curated row's metadata. Boundary-ambiguous locations such as parts of Gbagada, Maryland, Magodo Phase 1 and Abule Egba were not seeded under a guessed LGA.

The location API supports parent-child browsing, global location search and place-aware room filtering. Selecting a country shows its room, immediate states and ancestor rooms; selecting a state shows its room and immediate LGAs; selecting an LGA shows its room and curated neighbourhood rooms. This avoids dumping every descendant into a single list.

More Nigerian neighbourhoods/campuses and validated state/province hierarchies for other countries remain to be curated.

## Pre-created permanent rooms

There are **1,209 public permanent rooms** in the database:
- 40 topic communities.
- 10 language rooms (English, Nigerian Pidgin, Yoruba, Igbo, Hausa, Tiv, Efik, Edo, French and Swahili).
- 1 campus community.
- 1,158 place rooms for every indexed country/area, Nigerian state/FCT, LGA and curated Lagos neighbourhood.

NeaRer maintains the permanent catalogue, and members may create additional public rooms only with active paid Room Creator or Multi-Room entitlements. The authenticated backend enforces room-count limits and creates the owner membership. Verified official organisation rooms are separate and provisioned only by the founder-reviewed activation workflow. One-location-room-per-place is enforced by a partial unique index. General discovery hides the large location-room set until a place is selected.

## Verification and official organisation activation

- The private verification bucket is `nearer-room-verification`; it is created lazily by the Edge Function as private storage.
- Applicants can upload PDF, JPG or PNG documents up to 10 MB through short-lived signed upload links. The client never receives service-role credentials or private object paths.
- The founder review queue checks the existing GiftRush `users.is_verified_founder`, `account_status='ACTIVE'` and `is_suspended=false` fields. No new staff-role system was created.
- Founder-only document review uses the service-role-only `review_nearer_room_document` RPC and records review history.
- An organisation can pay its registration fee only after at least one submitted document is approved and no document review remains pending.
- Founder-only organisation approval uses `review_nearer_room_organisation`. It requires a paid registration and approved documents, then creates/activates one official organisation room and makes the organisation publicly discoverable.
- Payment alone never verifies an organisation. Rejection suspends any existing official room and stores a private review reason.
- The founder queue receives temporary signed document-view URLs (10 minutes); public directory responses never expose legal identity or documents.

## Security boundaries

- RLS is enabled on all 24 Rooms tables.
- Client table access is read-only. No direct client INSERT/UPDATE/DELETE policies exist.
- Legal identity, private document paths/reviewer notes, campaign spend, live-provider references and audit records are separated from public data.
- Product prices and active flags are server-only.
- Entitlements are readable only by their owning user.
- All writes, role changes, payment fulfilment, verification decisions and moderation are server-side.
- The Supabase service-role key is never embedded in Android.
- Payment completion and ownership transfer are atomic service-role-only RPCs.

## Server functions deployed

### `nearer-rooms` (JWT required, version 11)

Actions cover:
- Directory, location browse/search, organisations, live, events, opportunities, personal rooms and personal organisation applications.
- Public join/leave and text messaging with membership checks/rate limiting.
- Paid room creation with audience-scope/location-level validation.
- Premium Admin invitation acceptance; an ADMIN role requires active Premium Admin entitlement. OWNER remains owner-level authority and MODERATOR is a separate safety role.
- Reports, moderation, admin invitations and atomic ownership transfer.
- Organisation application, private upload-link creation, upload confirmation and failed-upload cleanup.
- Founder access check, private verification queue, document review and official organisation approval/rejection.
- Event/opportunity submission, campaign application and Paystack payment initialization/verification.
- Explicit no-provider response for live media until SFU is configured.

### Existing `giftrush-paystack-webhook` (version 5)

The existing GiftRush webhook routes Rooms references through the idempotent Rooms payment completion RPC while preserving the original GiftRush `payment_transactions` branch. It verifies Paystack HMAC and re-verifies the transaction, amount, currency and metadata. Do not change the configured Paystack webhook URL.

## Payment and pricing state

Products exist for single/multi-room creation, Premium Admin, official organisation registration, local/national promotion and NeaRer Stars. All remain inactive with zero price until the owner approves pricing. No purchase is enabled yet.

The payment completion RPC is service-role only, idempotent and validates reference, user, provider transaction ID, amount and currency. Event ticketing and creator withdrawals remain disabled.

## Android integration currently on the feature branch

- Home Rooms entry and premium navy/gold discovery screen.
- Authenticated Supabase function client reuses the existing GiftRush session/refresh flow.
- Discover, Places, Churches, Organisations, My Organisations, Live, Events, Opportunities, My Rooms and founder-only Verification Desk.
- Places supports hierarchical navigation and direct global location search.
- Public join, authenticated text messaging and cross-links to Chats, Share and Games.
- Private Supabase Realtime client receives database-broadcast message_created events while a room is open in the foreground; reconnects with bounded backoff and closes when the room/app leaves foreground. This is feature-branch code and still awaits migration application, project private-channel setting and end-to-end validation.
- Paid room creation form includes category, audience scope and required location selection for local/state/country rooms. The authenticated create_room endpoint validates the selected location's actual hierarchy level and active paid entitlement allowance, then delegates room insertion and OWNER membership to the atomic room-creation RPC. A Deno policy module has regression tests for single/multi-room limits and location-scope matching.
- Organisation application captures public/legal details and supports private PDF/JPG/PNG document upload, status tracking and a founder-only review desk.
- Official organisation room activation is server-side and only occurs after approved documents and verified registration payment.
- Live voice/video is not connected yet; UI does not fabricate live sessions or audience counts.
- No media SDK dependency or APK build has been added.

## Remaining work

1. Curate more Nigerian neighbourhoods/campuses and validated global subdivisions.
2. Complete final Android compile/lint and physical-device acceptance for the document picker/upload flow.
3. Approve and activate Room Creator product pricing before enabling live checkout; the Android plan and checkout UI is already wired but correctly shows no purchasable plans while products remain inactive.
4. Select/load-test a WebRTC SFU and implement low-data public audio.
5. Implement official video broadcast (RTMP/WHIP ingest + HLS/CDN), Q&A and replay rights.
6. Complete live presence, reactions, voice replies, pinned messages and full room moderation UI.
7. Complete promotion analytics, creator tools, event ticketing and payout capability review.
8. Connect actual Share payloads and Classic Ludo challenges.
9. Test Paystack webhook replay/idempotency, RLS, admin review, storage upload and physical devices. No APK is built in this phase.
