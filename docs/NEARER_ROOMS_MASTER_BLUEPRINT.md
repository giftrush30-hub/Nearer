# NeaRer Rooms — Master Product, Architecture and Delivery Blueprint

Date: 14 December 2026  
Status: Approved product direction; implementation begins in isolated feature work  
Repository baseline: `main` at `5099cd47391c74412d76b1d0083e27ea53dd4aef`  
Backend baseline: Supabase project `GiftRush` (`pyajonhdhrmxcfrngqsx`), PostgreSQL 17, active

## 1. Product promise

**NeaRer Rooms — Live Communities.** Enter a community, discover real people, speak, type, learn, watch live programmes and build relationships.

Rooms is a public community network inside NeaRer, not a replacement for private Chats. It combines:
- NeaRer-maintained permanent public communities.
- Paid member-created additional public rooms with owner and co-administrator controls.
- Verified official rooms for churches, brands and other institutions.
- Place-based communities from country down to neighbourhood and campus.
- Live audio, official live video, events, local help and opportunities.
- Paid room administration, official verification and measured promotion.
- Connections to existing Chats, Share and Classic Ludo.

Public rooms are free to discover, join and participate in. Paid products fund room creation, administration, institutional verification and advertising reach; they do not sell public joining or the right to speak in ordinary public rooms.

## 2. The three room families

### 2.1 NeaRer-managed permanent rooms

NeaRer curates and maintains a broad catalogue. Members do not create these foundational rooms. Initial categories include Education, Business, Sports, Entertainment, Movies, Music, Lifestyle, Everyday Life, Technology, Gaming, Faith & Spirituality, Health & Wellness, Travel, Parenting, Relationships, Careers & Jobs, Community Help, and Politics & Society.

NeaRer can add, merge, rename, localise, pause or retire catalogue entries. Initial launch catalogue should contain a useful breadth (target 30–50), then grow based on real participation and moderation capacity.

### 2.2 Paid member-created additional public rooms

Alongside NeaRer's permanent catalogue, members may pay for a Room Creator entitlement and create additional public rooms. A single-room plan grants one member-created room; a Multi-Room licence grants the stated higher room allowance. The server checks active, paid entitlements and the owner's existing room count before creation. No client-side flag or payment callback can grant room creation.

The creator becomes OWNER and can manage the room, appoint co-administrators under the applicable administration entitlement, invite moderators, transfer ownership and request paid promotion. Room names, categories, descriptions and audience scope are validated; local, state and country rooms must be tied to a real catalogue location. NeaRer retains platform-wide moderation, suspension, recovery and anti-impersonation authority.

Paid creation buys the ability to establish a community, not exclusivity over public conversation. Anyone can discover and join public rooms freely, and joined members can speak without host approval or a compulsory speaker queue. Multiple-room licences govern the number of rooms a member may own; they do not create paid entry barriers.

### 2.3 Verified official organisation rooms

Churches, brands, schools, businesses and other institutions follow a separate official identity process. A normal Room Creator payment never confers an official badge or verified organisation identity. NeaRer creates official organisation rooms only after independent document review, authorised-representative checks and the separate registration payment.



Separate permanent official profiles and rooms are available for:
- Churches (priority launch category).
- Brands and companies.
- Schools and universities.
- Businesses, NGOs and other institutions.

Official status requires identity evidence and authorised-representative checks. Payment alone never creates a verified identity. Churches submit applicable legal registration evidence (such as CAC documentation where relevant), proof of authorised church representation and contact details verified through independent channels. Brands submit applicable business/trademark/authorisation evidence.

Workflow: application → private document upload → human review and independent contact verification → decision → registration payment → official profile/room activation. A rejected applicant is refunded according to a disclosed policy; payment is not proof of legitimacy.

Documents must be private, encrypted in transit, access-controlled, audited and retained only as long as needed. Public profiles show approved identity details, not private documents. Provide renewal, revocation, impersonation reporting and appeal.

Official organisation room tools: multiple authorised administrators, branded profile, programme schedule, live dashboard, announcements, live chat, audience/engagement analytics and approved replay publishing.

## 3. Place communities

Location hierarchy:
1. Country.
2. State / province / region.
3. Local government / district.
4. City / town.
5. Neighbourhood / community.
6. Campus and institution communities.

Nigeria examples: Lagos → Alimosho LGA → Ikotun. A person can enter Ikotun and discover the Ikotun community and its topical subcommunities (business, education, sports, events, help and recommendations). Similar location trees should be available internationally.

Location rooms are platform-managed permanent entries. Members do not create duplicate neighbourhood rooms. Users choose their displayed home/community locations; location may be suggested only with clear permission. Never show exact GPS coordinates, street addresses or live movement. Joining a community does not prove a person lives there.

Existing GiftRush `marketplace_locations` contains a country/state/LGA structure (the current Lagos seed reports 20 LGAs). It is a useful source to reconcile, not a complete neighbourhood/campus directory. Build a dedicated hierarchical room-location catalogue and import verified location data in batches. Keep source, spelling, parent-child relationships and update date. Do not invent LGAs or neighbourhoods.

Place features:
- What's Happening Here: community notices and discussions.
- Find Your People: interests and mutual rooms.
- Local Help & Recommendations.
- Local Business Corner linking to the future Business Center.
- Campus communities.
- Moving Here / New to This Area.
- Home Connection for diaspora members following a hometown.
- Local events and opportunities.

## 4. Conversation experience

### Ordinary open-audio community rooms
- A member joins and can speak immediately; no host approval, raise-hand queue or invitation gate.
- Text chat, voice replies/notes, reactions, reply-to-message, pinned useful information and shared links/files.
- Presence: who is around, speakers/listeners and voice activity.
- Per-person volume, self-mute, block, report and leave controls.
- Reconnect, low-data mode, clear network state and audio usage indicator.
- Avoid default recording. Room Memory stores opted-in/pinned useful information, not private voice recordings.

Room administrators can remove abusive content, mute or ban an account for documented rule violations, and escalate reports. They cannot use paid admin status to silence ordinary good-faith participants or create a general speaking-permission queue. NeaRer platform safety controls always apply.

### Official programme broadcast
A church or institution can run a one-to-many video/audio broadcast. Audience members can watch, react and participate in live chat. Optional moderated Q&A segments may temporarily allow audience microphones. This is a separate broadcast mode, not a change to ordinary public room speaking rights.

### Room activities and social utilities
- Polls, quizzes, challenges, events and guest sessions.
- Room Friends, follow, mutual rooms and Quick Rejoin.
- Ask the Community, Conversation Highlights and saved useful resources.
- Language rooms: English, Nigerian Pidgin, Yoruba, Igbo, Hausa, Tiv, Efik, Edo and more.
- Cross-border communities and Room-to-Room Community Exchanges.
- Campus debates, joint church programmes, brand launches and expert workshops.

## 5. Live media architecture

Supabase remains the system of record for users, room metadata, membership, messages, event schedules, verification status, campaigns, entitlements, payments and audit history. Supabase Realtime Presence is for low-frequency online/member state; Broadcast is for transient room events and realtime chat signalling. Do not use database row-change streams for every high-frequency audio meter update.

Group voice and video require a dedicated WebRTC SFU; peer-to-peer full mesh is not suitable for larger rooms. LiveKit is the leading candidate because it has Android SDKs, SFU routing, adaptive media controls and ingress/egress support. This is a candidate, not a committed provider: compare managed and self-hosted costs, regional latency, concurrency, TURN usage, operational staffing, data residency and service-level requirements before selecting it.

Initial media scope:
- Audio-first ordinary rooms.
- Opus audio, low bitrate, adaptive network quality, echo cancellation, noise handling and reconnect.
- Video initially limited to approved institutional broadcasts and controlled events.
- Adaptive video quality, audio-only fallback, explicit data-saving mode and no autoplay of high-resolution streams.
- Separate room identity from transient live session. A room persists when nobody is present; live session ends after the final participant leaves or the broadcaster ends.
- Do not promise unlimited viewers or millions of concurrent live users before capacity and cost tests.

For church/brand broadcasts, evaluate RTMP/WHIP/SRT ingest and HLS/egress or a provider's equivalent. Replays are optional, authorised by the broadcaster and subject to rights/privacy. No automatic recording of ordinary room conversations.

## 6. Room discovery and promotion marketplace

Discovery sections: Discover, Places, Churches, Official Organisations, Live & Events, Opportunities. Search should understand natural queries such as “people in Ikotun”, “churches live now”, “Yoruba rooms”, “football discussions”, “Nigerians in Canada” and “business owners in Lagos”.

Ranking can combine relevance, freshness, room quality, genuine activity, safety status, language, chosen location and user interests. Sponsored placements must be clearly labelled and never masquerade as organic results.

Campaign products:
- Featured placement in category.
- Selected city/LGA/state promotion.
- National campaign.
- International campaign.
- Featured live programme.
- Sponsored event reminder to opted-in users.
- Room of the week.
- Campaign share link.

Offer fixed packages for smaller campaigns and possibly bidding for limited premium inventory later. Report actual impressions, unique reach, room visits, joins, live attendance and engagement. Do not guarantee millions of views; sell defined placement and verifiable delivery, with clear refund/credit rules for under-delivery.

## 7. Monetisation

Keep the products independently priced:
1. Single-room Creator entitlement.
2. Multi-Room Creator licence with a defined room allowance.
3. Premium administration / co-administrator tools.
4. Official organisation registration and verification.
5. Room promotion and advertising campaigns.
6. Optional ticketed expert workshops and special events.
7. Virtual gifts using a separate NeaRer Stars ledger.
8. Optional premium profile/official-room cosmetics and organisation tools.
9. Later creator programme and organisation analytics.

Public room joining and ordinary speaking remain free. Do not make Room XP or game XP cash. Avoid gambling, wagering, pay-to-win and paid access to private Chats.

Gift economy must be auditable: immutable ledger, idempotency keys, no duplicate credits, refunds/reversals, clear platform commission and user spending safeguards. Never credit a purchase from a client callback alone.

### Paystack / GiftRush integration

Existing GiftRush Supabase already has a Paystack payment Edge Function and Paystack webhook. The current payment function supports only configured plan keys (GENERAL_ACCESS, MARKETPLACE, SKILLS_SERVICES) and writes to `payment_transactions`; it does not yet implement room creation, promotion or Stars. The webhook validates the Paystack HMAC signature, re-verifies the transaction and checks amount/currency/metadata before calling the existing completion RPC.

Do not silently reuse an unrelated plan key or change current membership billing. Add explicit room product keys and a separate, idempotent fulfilment path after a code review of the current completion RPC and platform settings. Keep secret keys server-side. Verify amount, currency, transaction reference, user, purpose and status on the server. A webhook and a user-initiated verify request must be safe to process more than once.

Paystack documents Transfers in Nigeria, Ghana, South Africa and Kenya, but availability depends on the merchant account and configuration. Creator payouts are a later phase: verify the actual GiftRush merchant account's transfer permissions, KYC, balance, limits, OTP and reconciliation before promising withdrawals. Receiving payments and paying creators are separate capabilities.

## 8. Connections to existing NeaRer departments

- Chats: tap a member profile to follow/add and continue privately in existing Chats; room conversation never becomes a private thread.
- Share: share user-selected files, documents, images, links and resources using existing Share infrastructure; no auto-download.
- Games: launch Classic Ludo challenges/game nights from rooms, return to conversation after a match, share results. Reuse existing game protocol and identity.
- Existing Home, Chats, Share, Games and People flows must remain intact. Do not duplicate messaging, file transfer, profiles, identity, wallet or Ludo systems.

## 9. Safety, privacy and integrity

- Clear community rules and age-appropriate safeguards.
- Report, block, personal mute, room-level moderation, appeals and platform escalation.
- Rate limits and anti-spam controls for messages, room creation, invitations and promotions.
- Impersonation and trademark checks for names/logos.
- Private organisation documents and restricted signed access.
- No precise location disclosure; users choose displayed locality.
- Data minimisation, retention windows and deletion/export policies.
- No public access to admin notes, private verification files, payments or internal analytics.
- Audit all owner/admin, verification, payment, moderation and promotion actions.
- Paid status does not bypass safety or platform review.

## 10. Delivery plan and acceptance gates

### Phase 0 — audit and architecture (current)
- Audit app navigation, Compose style, auth/session API, GiftRush schema, payment Edge Functions, location seed, RLS and CI.
- Record baseline main SHA and create isolated feature branch.
- Do not modify main or build APK.
- Produce product and security model.

### Phase 1 — data and policy foundation
- Additive schema for rooms, memberships, locations, organisations, private verification metadata, live sessions, events, campaigns, payments, gifts, reports and opportunities.
- RLS enabled on every exposed table; read-only client grants where necessary; all writes through authenticated Edge Functions.
- Test unauthorised access, owner/member boundaries, duplicate payments and idempotency.

### Phase 2 — premium Android experience
- Rooms entry point and polished navy/gold discovery.
- Search, category, Places hierarchy, Churches and Official Organisations.
- Room details, join/leave, presence, voice/text conversation UI.
- Owner/admin dashboard and room creation application.
- Integrate only after route/back-stack audit.

### Phase 3 — real-time voice and text
- Supabase Broadcast/Presence for room events, not media transport.
- SFU proof of concept; network/data tests on physical Android devices.
- Audio-only open rooms with immediate member speaking and personal controls.
- Low-data/reconnect and concurrency tests.

### Phase 4 — verified organisations and live video
- Private document submission, human verification queue and official room activation.
- Institutional live dashboard, scheduling, video broadcast, live chat and optional Q&A.
- Streaming rights, moderation, privacy, costs and load tests.

### Phase 5 — commercial marketplace
- Official organisation administration subscriptions, promotions, events and analytics.
- Extend Paystack using explicit product codes and server-verified idempotent fulfilment.
- Stars/gifts and creator payouts only after separate ledger and transfer review.

### Phase 6 — advanced community network
- Opportunities, language communities, cross-border communities, room exchanges, polls/quizzes, room memory, campus network, local help, Business Center connections and Games integration.

### Release acceptance
- All existing active features remain working.
- No app startup crash, no navigation/back regression, no offline Chats/Share regression.
- Unit tests and relevant instrumentation tests pass.
- Supabase security/performance advisors reviewed.
- RLS tests cover anonymous, authenticated non-member, member, owner, admin, moderator and suspended user.
- Payment tests cover duplicate webhook, wrong amount/currency/user, failed and refunded transactions.
- Live media tested on low-end Android hardware and constrained Nigerian mobile networks.
- APK/AAB size measured before and after; no unneeded heavy SDKs bundled.
- Physical device acceptance remains required; CI success is not a substitute.

## 11. Known baseline facts and constraints

- Native Kotlin + Jetpack Compose Android app.
- Current minSdk 26 (Android 8.0), compileSdk 36, targetSdk 35.
- Current app is one Gradle module; keep first Rooms foundations lightweight.
- Main already has offline nearby communication, encrypted Chats, Share/HyperTransfer, Classic Ludo, online account/session foundations and a separate People area.
- Main README explicitly says internet multiplayer and live voice calls are not complete.
- GiftRush Supabase is PostgreSQL 17 and active.
- Existing `marketplace_locations` includes Lagos LGA seed.
- Existing call-session/signalling tables are for direct one-to-one calls; do not repurpose them as a group SFU.
- Existing Supabase security advisors report several exposed SECURITY DEFINER RPC warnings and leaked-password protection disabled. These are pre-existing platform findings and must be considered before expanding public write surfaces.
- No Rooms schema or dedicated Rooms source module was found on main during this audit.

## 12. Research references

- LiveKit SFU architecture: https://docs.livekit.io/reference/internals/livekit-sfu/
- LiveKit platform overview and Android/iOS SDKs: https://docs.livekit.io/intro/about/
- LiveKit Android SDK reference: https://docs.livekit.io/reference/client-sdk-android/
- Supabase Realtime authorization: https://supabase.com/docs/guides/realtime/authorization
- Supabase Presence guidance: https://supabase.com/docs/guides/realtime/presence
- Supabase Broadcast: https://supabase.com/docs/guides/realtime/broadcast
- Supabase Storage security: https://supabase.com/docs/guides/storage/security/access-control
- Paystack accept payments: https://paystack.com/docs/payments/accept-payments/
- Paystack transfers: https://paystack.com/docs/transfers/
