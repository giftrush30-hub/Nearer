-- NeaRer Rooms foundation. Additive only; existing GiftRush tables/functions are untouched.
create table public.nearer_room_locations (
 id uuid primary key default gen_random_uuid(),
 parent_id uuid references public.nearer_room_locations(id) on delete restrict,
 level text not null check (level in ('COUNTRY','STATE','LGA','CITY','NEIGHBOURHOOD','CAMPUS','LANGUAGE')),
 name text not null check (char_length(btrim(name)) between 1 and 120),
 slug text not null check (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
 country_code text, is_active boolean not null default true,
 source_name text, source_updated_at timestamptz,
 metadata jsonb not null default '{}'::jsonb, created_at timestamptz not null default now()
);
create unique index nearer_room_locations_parent_slug_uq on public.nearer_room_locations
 (coalesce(parent_id,'00000000-0000-0000-0000-000000000000'::uuid),lower(slug));
create index nearer_room_locations_parent_idx on public.nearer_room_locations(parent_id,level) where is_active;

create table public.nearer_rooms (
 id uuid primary key default gen_random_uuid(),
 slug text not null unique check (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
 name text not null check (char_length(btrim(name)) between 3 and 48),
 description text not null default '' check (char_length(description)<=500),
 category text not null,
 room_kind text not null check (room_kind in ('PLATFORM_COMMUNITY','MEMBER_CREATED','LOCATION','CAMPUS','LANGUAGE','OFFICIAL_ORGANISATION')),
 status text not null default 'PENDING_REVIEW' check (status in ('DRAFT','PENDING_REVIEW','ACTIVE','SUSPENDED','ARCHIVED')),
 is_public boolean not null default true check (is_public=true),
 audience_scope text not null default 'GLOBAL' check (audience_scope in ('NEIGHBOURHOOD','LOCAL_GOVERNMENT','CITY','STATE','COUNTRY','INTERNATIONAL','GLOBAL')),
 owner_user_id uuid references auth.users(id) on delete set null,
 location_id uuid references public.nearer_room_locations(id) on delete set null,
 organisation_id uuid, cover_image_path text, language_code text,
 member_count bigint not null default 0 check (member_count>=0),
 created_at timestamptz not null default now(), updated_at timestamptz not null default now(),
 metadata jsonb not null default '{}'::jsonb
);
create index nearer_rooms_discovery_idx on public.nearer_rooms(category,audience_scope,created_at desc) where status='ACTIVE' and is_public;
create index nearer_rooms_owner_idx on public.nearer_rooms(owner_user_id,status);
create index nearer_rooms_location_idx on public.nearer_rooms(location_id,status) where status='ACTIVE';

create table public.nearer_room_organisations (
 id uuid primary key default gen_random_uuid(),
 owner_user_id uuid not null references auth.users(id) on delete restrict,
 organisation_type text not null check (organisation_type in ('CHURCH','BRAND','SCHOOL','UNIVERSITY','BUSINESS','NGO','INSTITUTION','OTHER')),
 public_name text not null check (char_length(btrim(public_name)) between 2 and 120),
 legal_name text not null check (char_length(btrim(legal_name)) between 2 and 180),
 slug text not null unique check (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
 country text not null, state_or_region text, city text, website_url text, public_contact_email text,
 verification_status text not null default 'PENDING' check (verification_status in ('PENDING','APPROVED','REJECTED','EXPIRED','SUSPENDED')),
 registration_payment_status text not null default 'UNPAID' check (registration_payment_status in ('UNPAID','PENDING','PAID','REFUNDED')),
 verified_at timestamptz, reviewed_at timestamptz,
 reviewed_by uuid references auth.users(id) on delete set null,
 review_note_private text, created_at timestamptz not null default now(),
 updated_at timestamptz not null default now(), metadata jsonb not null default '{}'::jsonb
);
alter table public.nearer_rooms add constraint nearer_rooms_organisation_fk
 foreign key (organisation_id) references public.nearer_room_organisations(id) on delete set null;
create index nearer_room_organisations_owner_idx on public.nearer_room_organisations(owner_user_id);
create index nearer_room_organisations_directory_idx on public.nearer_room_organisations(organisation_type,public_name)
 where verification_status='APPROVED' and registration_payment_status='PAID';

create table public.nearer_room_verification_documents (
 id uuid primary key default gen_random_uuid(),
 organisation_id uuid not null references public.nearer_room_organisations(id) on delete cascade,
 uploaded_by uuid not null references auth.users(id) on delete restrict,
 document_type text not null, private_object_path text not null unique,
 review_status text not null default 'PENDING' check (review_status in ('PENDING','APPROVED','REJECTED','EXPIRED')),
 reviewed_by uuid references auth.users(id) on delete set null, reviewed_at timestamptz,
 private_review_note text, created_at timestamptz not null default now()
);
create index nearer_room_documents_org_idx on public.nearer_room_verification_documents(organisation_id,created_at desc);

create table public.nearer_room_memberships (
 id uuid primary key default gen_random_uuid(),
 room_id uuid not null references public.nearer_rooms(id) on delete cascade,
 user_id uuid not null references auth.users(id) on delete cascade,
 role text not null default 'MEMBER' check (role in ('OWNER','ADMIN','MODERATOR','MEMBER')),
 member_status text not null default 'ACTIVE' check (member_status in ('ACTIVE','MUTED','BANNED','LEFT')),
 joined_at timestamptz not null default now(), last_seen_at timestamptz, muted_until timestamptz,
 unique(room_id,user_id)
);
create index nearer_room_memberships_user_idx on public.nearer_room_memberships(user_id,joined_at desc);
create index nearer_room_memberships_room_idx on public.nearer_room_memberships(room_id,role) where member_status='ACTIVE';

create table public.nearer_room_messages (
 id uuid primary key default gen_random_uuid(),
 room_id uuid not null references public.nearer_rooms(id) on delete cascade,
 sender_user_id uuid not null references auth.users(id) on delete restrict,
 message_type text not null default 'TEXT' check (message_type in ('TEXT','VOICE_NOTE','FILE','IMAGE','LINK','ANNOUNCEMENT','SYSTEM')),
 body text not null default '' check (char_length(body)<=10000),
 attachment_metadata jsonb not null default '{}'::jsonb,
 reply_to_message_id uuid references public.nearer_room_messages(id) on delete set null,
 is_pinned boolean not null default false, deleted_at timestamptz, created_at timestamptz not null default now()
);
create index nearer_room_messages_timeline_idx on public.nearer_room_messages(room_id,created_at desc);

create table public.nearer_room_live_sessions (
 id uuid primary key default gen_random_uuid(),
 room_id uuid not null references public.nearer_rooms(id) on delete cascade,
 mode text not null check (mode in ('OPEN_AUDIO','OFFICIAL_VIDEO_BROADCAST','INTERACTIVE_Q_AND_A')),
 status text not null default 'SCHEDULED' check (status in ('SCHEDULED','LIVE','ENDED','CANCELLED')),
 media_provider text, provider_room_key text,
 host_user_id uuid references auth.users(id) on delete set null,
 audience_count bigint not null default 0 check (audience_count>=0),
 scheduled_at timestamptz, started_at timestamptz, ended_at timestamptz,
 created_at timestamptz not null default now(), metadata jsonb not null default '{}'::jsonb
);
create unique index nearer_room_one_live_session_uq on public.nearer_room_live_sessions(room_id) where status='LIVE';
create index nearer_room_live_discovery_idx on public.nearer_room_live_sessions(status,scheduled_at) where status in ('SCHEDULED','LIVE');

create table public.nearer_room_events (
 id uuid primary key default gen_random_uuid(),
 room_id uuid not null references public.nearer_rooms(id) on delete cascade,
 created_by uuid not null references auth.users(id) on delete restrict,
 title text not null check (char_length(btrim(title)) between 3 and 140),
 description text not null default '' check (char_length(description)<=5000),
 event_type text not null,
 status text not null default 'DRAFT' check (status in ('DRAFT','PUBLISHED','CANCELLED','COMPLETED')),
 starts_at timestamptz not null, ends_at timestamptz,
 live_session_id uuid references public.nearer_room_live_sessions(id) on delete set null,
 replay_url text, is_ticketed boolean not null default false,
 ticket_price numeric(12,2), currency text not null default 'NGN',
 created_at timestamptz not null default now(), updated_at timestamptz not null default now(),
 check (ends_at is null or ends_at>starts_at),
 check (not is_ticketed or (ticket_price is not null and ticket_price>0))
);
create index nearer_room_events_schedule_idx on public.nearer_room_events(starts_at) where status='PUBLISHED';

create table public.nearer_room_campaigns (
 id uuid primary key default gen_random_uuid(),
 room_id uuid not null references public.nearer_rooms(id) on delete cascade,
 owner_user_id uuid not null references auth.users(id) on delete restrict,
 campaign_type text not null check (campaign_type in ('FEATURED_ROOM','CATEGORY_SPOTLIGHT','LOCAL_FEATURED','STATE_CAMPAIGN','NATIONAL_CAMPAIGN','GLOBAL_CAMPAIGN','LIVE_EVENT')),
 placement text not null,
 status text not null default 'PENDING_REVIEW' check (status in ('DRAFT','PENDING_REVIEW','SCHEDULED','ACTIVE','PAUSED','COMPLETED','REJECTED')),
 approved_at timestamptz, approved_by uuid references auth.users(id) on delete set null, paid_at timestamptz,
 starts_at timestamptz not null, ends_at timestamptz not null,
 budget numeric(14,2) not null check (budget>0), currency text not null default 'NGN',
 target_location_id uuid references public.nearer_room_locations(id) on delete set null,
 impressions bigint not null default 0 check (impressions>=0),
 unique_reach bigint not null default 0 check (unique_reach>=0),
 clicks bigint not null default 0 check (clicks>=0), joins bigint not null default 0 check (joins>=0),
 created_at timestamptz not null default now(), metadata jsonb not null default '{}'::jsonb,
 check (ends_at>starts_at)
);
create index nearer_room_campaigns_delivery_idx on public.nearer_room_campaigns(status,starts_at,ends_at);

create table public.nearer_room_payments (
 id uuid primary key default gen_random_uuid(),
 user_id uuid not null references auth.users(id) on delete restrict,
 room_id uuid references public.nearer_rooms(id) on delete set null,
 organisation_id uuid references public.nearer_room_organisations(id) on delete set null,
 purpose text not null check (purpose in ('ROOM_CREATION','ADMIN_SUBSCRIPTION','MULTI_ROOM_LICENSE','OFFICIAL_REGISTRATION','ROOM_PROMOTION','EVENT_TICKET','STAR_PURCHASE')),
 provider text not null default 'PAYSTACK', reference text not null unique,
 provider_transaction_id text unique, amount numeric(14,2) not null check (amount>0),
 currency text not null, payment_status text not null default 'INITIALIZED'
  check (payment_status in ('INITIALIZED','PENDING','SUCCESS','FAILED','REFUNDED','REVERSED')),
 idempotency_key text not null unique, verified_at timestamptz,
 created_at timestamptz not null default now(), metadata jsonb not null default '{}'::jsonb
);
create index nearer_room_payments_user_idx on public.nearer_room_payments(user_id,created_at desc);

create table public.nearer_room_star_wallets (
 user_id uuid primary key references auth.users(id) on delete cascade,
 balance bigint not null default 0 check (balance>=0), updated_at timestamptz not null default now()
);
create table public.nearer_room_star_ledger (
 id uuid primary key default gen_random_uuid(),
 user_id uuid not null references auth.users(id) on delete restrict,
 room_id uuid references public.nearer_rooms(id) on delete set null,
 related_user_id uuid references auth.users(id) on delete set null,
 payment_id uuid references public.nearer_room_payments(id) on delete set null,
 entry_type text not null check (entry_type in ('PURCHASE','GIFT_SENT','GIFT_RECEIVED','REFUND','ADJUSTMENT')),
 stars_delta bigint not null check (stars_delta<>0),
 idempotency_key text not null unique, created_at timestamptz not null default now(),
 metadata jsonb not null default '{}'::jsonb
);
create index nearer_room_star_ledger_user_idx on public.nearer_room_star_ledger(user_id,created_at desc);

create table public.nearer_room_opportunities (
 id uuid primary key default gen_random_uuid(),
 room_id uuid not null references public.nearer_rooms(id) on delete cascade,
 publisher_user_id uuid not null references auth.users(id) on delete restrict,
 title text not null check (char_length(btrim(title)) between 3 and 160),
 description text not null default '' check (char_length(description)<=8000),
 opportunity_type text not null check (opportunity_type in ('JOB','INTERNSHIP','SCHOLARSHIP','TRAINING','APPRENTICESHIP','VOLUNTEER','BUSINESS','OTHER')),
 location_id uuid references public.nearer_room_locations(id) on delete set null,
 application_url text, expires_at timestamptz,
 status text not null default 'PENDING_REVIEW' check (status in ('PENDING_REVIEW','PUBLISHED','REJECTED','EXPIRED','CLOSED')),
 verified_source boolean not null default false, created_at timestamptz not null default now()
);
create index nearer_room_opportunities_discovery_idx on public.nearer_room_opportunities(opportunity_type,created_at desc) where status='PUBLISHED';

create table public.nearer_room_reports (
 id uuid primary key default gen_random_uuid(),
 room_id uuid not null references public.nearer_rooms(id) on delete cascade,
 reporter_user_id uuid not null references auth.users(id) on delete restrict,
 target_user_id uuid references auth.users(id) on delete set null,
 target_message_id uuid references public.nearer_room_messages(id) on delete set null,
 reason text not null, details text not null default '' check (char_length(details)<=4000),
 status text not null default 'OPEN' check (status in ('OPEN','UNDER_REVIEW','ACTIONED','DISMISSED')),
 created_at timestamptz not null default now()
);
create index nearer_room_reports_queue_idx on public.nearer_room_reports(status,created_at);

create table public.nearer_room_follows (
 user_id uuid not null references auth.users(id) on delete cascade,
 room_id uuid not null references public.nearer_rooms(id) on delete cascade,
 created_at timestamptz not null default now(), primary key(user_id,room_id)
);
create table public.nearer_room_saved_items (
 id uuid primary key default gen_random_uuid(),
 user_id uuid not null references auth.users(id) on delete cascade,
 room_id uuid not null references public.nearer_rooms(id) on delete cascade,
 item_type text not null check (item_type in ('MESSAGE','ANNOUNCEMENT','EVENT','RESOURCE','HIGHLIGHT')),
 item_key text not null, title text not null default '',
 content_snapshot jsonb not null default '{}'::jsonb, created_at timestamptz not null default now(),
 unique(user_id,room_id,item_type,item_key)
);
create table public.nearer_room_admin_invites (
 id uuid primary key default gen_random_uuid(),
 room_id uuid not null references public.nearer_rooms(id) on delete cascade,
 invited_by uuid not null references auth.users(id) on delete restrict,
 invited_user_id uuid not null references auth.users(id) on delete cascade,
 invited_role text not null check (invited_role in ('ADMIN','MODERATOR')),
 invite_status text not null default 'PENDING' check (invite_status in ('PENDING','ACCEPTED','DECLINED','EXPIRED','REVOKED')),
 expires_at timestamptz not null, created_at timestamptz not null default now(),
 unique(room_id,invited_user_id)
);
create table public.nearer_room_audit_events (
 id uuid primary key default gen_random_uuid(),
 room_id uuid references public.nearer_rooms(id) on delete set null,
 organisation_id uuid references public.nearer_room_organisations(id) on delete set null,
 actor_user_id uuid references auth.users(id) on delete set null,
 event_type text not null, details jsonb not null default '{}'::jsonb,
 created_at timestamptz not null default now()
);
create index nearer_room_audit_events_room_idx on public.nearer_room_audit_events(room_id,created_at desc);

-- Validated starter data from the existing GiftRush Lagos LGA catalogue.
do $$
declare n uuid; l uuid; a uuid;
begin
 insert into public.nearer_room_locations(level,name,slug,country_code,source_name)
 values ('COUNTRY','Nigeria','nigeria','NG','GiftRush location catalogue') on conflict do nothing;
 select id into n from public.nearer_room_locations where parent_id is null and slug='nigeria';
 insert into public.nearer_room_locations(parent_id,level,name,slug,country_code,source_name)
 values (n,'STATE','Lagos','lagos','NG','GiftRush marketplace_locations') on conflict do nothing;
 select id into l from public.nearer_room_locations where parent_id=n and slug='lagos';
 insert into public.nearer_room_locations(parent_id,level,name,slug,country_code,source_name) values
 (l,'LGA','Agege','agege','NG','GiftRush marketplace_locations'),
 (l,'LGA','Ajeromi-Ifelodun','ajeromi-ifelodun','NG','GiftRush marketplace_locations'),
 (l,'LGA','Alimosho','alimosho','NG','GiftRush marketplace_locations'),
 (l,'LGA','Amuwo-Odofin','amuwo-odofin','NG','GiftRush marketplace_locations'),
 (l,'LGA','Apapa','apapa','NG','GiftRush marketplace_locations'),
 (l,'LGA','Badagry','badagry','NG','GiftRush marketplace_locations'),
 (l,'LGA','Epe','epe','NG','GiftRush marketplace_locations'),
 (l,'LGA','Eti-Osa','eti-osa','NG','GiftRush marketplace_locations'),
 (l,'LGA','Ibeju-Lekki','ibeju-lekki','NG','GiftRush marketplace_locations'),
 (l,'LGA','Ifako-Ijaiye','ifako-ijaiye','NG','GiftRush marketplace_locations'),
 (l,'LGA','Ikeja','ikeja','NG','GiftRush marketplace_locations'),
 (l,'LGA','Ikorodu','ikorodu','NG','GiftRush marketplace_locations'),
 (l,'LGA','Kosofe','kosofe','NG','GiftRush marketplace_locations'),
 (l,'LGA','Lagos Island','lagos-island','NG','GiftRush marketplace_locations'),
 (l,'LGA','Lagos Mainland','lagos-mainland','NG','GiftRush marketplace_locations'),
 (l,'LGA','Mushin','mushin','NG','GiftRush marketplace_locations'),
 (l,'LGA','Ojo','ojo','NG','GiftRush marketplace_locations'),
 (l,'LGA','Oshodi-Isolo','oshodi-isolo','NG','GiftRush marketplace_locations'),
 (l,'LGA','Shomolu','shomolu','NG','GiftRush marketplace_locations'),
 (l,'LGA','Surulere','surulere','NG','GiftRush marketplace_locations')
 on conflict do nothing;
 select id into a from public.nearer_room_locations where parent_id=l and slug='alimosho';
 insert into public.nearer_room_locations(parent_id,level,name,slug,country_code,source_name)
 values (a,'NEIGHBOURHOOD','Ikotun','ikotun','NG','NeaRer curated starter neighbourhood') on conflict do nothing;
end $$;

-- RLS everywhere; clients are read-only until trusted server workflows are ready.
do $$
declare t text;
begin
 foreach t in array array[
 'nearer_room_locations','nearer_rooms','nearer_room_organisations','nearer_room_verification_documents',
 'nearer_room_memberships','nearer_room_messages','nearer_room_live_sessions','nearer_room_events',
 'nearer_room_campaigns','nearer_room_payments','nearer_room_star_wallets','nearer_room_star_ledger',
 'nearer_room_opportunities','nearer_room_reports','nearer_room_follows','nearer_room_saved_items',
 'nearer_room_admin_invites','nearer_room_audit_events'
 ] loop
  execute format('alter table public.%I enable row level security',t);
  execute format('revoke all on table public.%I from anon,authenticated',t);
  execute format('grant all on table public.%I to service_role',t);
  execute format('grant select on table public.%I to authenticated',t);
 end loop;
end $$;

create policy "room locations active catalogue read" on public.nearer_room_locations for select to authenticated using (is_active=true);
create policy "public active rooms and own room drafts read" on public.nearer_rooms for select to authenticated
 using ((status='ACTIVE' and is_public=true) or owner_user_id=(select auth.uid()));
create policy "verified organisation directory and owner read" on public.nearer_room_organisations for select to authenticated
 using ((verification_status='APPROVED' and registration_payment_status='PAID') or owner_user_id=(select auth.uid()));
create policy "organisation owner can read document review metadata" on public.nearer_room_verification_documents for select to authenticated
 using (exists(select 1 from public.nearer_room_organisations o where o.id=organisation_id and o.owner_user_id=(select auth.uid())));
create policy "members can read their own room membership" on public.nearer_room_memberships for select to authenticated using (user_id=(select auth.uid()));
create policy "active room members can read room messages" on public.nearer_room_messages for select to authenticated
 using (exists(select 1 from public.nearer_room_memberships m where m.room_id=nearer_room_messages.room_id and m.user_id=(select auth.uid()) and m.member_status='ACTIVE'));
create policy "live public room sessions read" on public.nearer_room_live_sessions for select to authenticated
 using (status='LIVE' and exists(select 1 from public.nearer_rooms r where r.id=room_id and r.status='ACTIVE' and r.is_public=true));
create policy "published events and own event drafts read" on public.nearer_room_events for select to authenticated
 using (created_by=(select auth.uid()) or (status='PUBLISHED' and exists(select 1 from public.nearer_rooms r where r.id=room_id and r.status='ACTIVE' and r.is_public=true)));
create policy "active paid approved campaigns and owner read" on public.nearer_room_campaigns for select to authenticated
 using (owner_user_id=(select auth.uid()) or (status='ACTIVE' and approved_at is not null and paid_at is not null and now()>=starts_at and now()<ends_at));
create policy "users read their own room payments" on public.nearer_room_payments for select to authenticated using (user_id=(select auth.uid()));
create policy "users read their own star wallet" on public.nearer_room_star_wallets for select to authenticated using (user_id=(select auth.uid()));
create policy "users read their own star ledger" on public.nearer_room_star_ledger for select to authenticated using (user_id=(select auth.uid()));
create policy "published opportunities in active public rooms read" on public.nearer_room_opportunities for select to authenticated
 using (publisher_user_id=(select auth.uid()) or (status='PUBLISHED' and exists(select 1 from public.nearer_rooms r where r.id=room_id and r.status='ACTIVE' and r.is_public=true)));
create policy "reporters read their own room reports" on public.nearer_room_reports for select to authenticated using (reporter_user_id=(select auth.uid()));
create policy "users read their own room follows" on public.nearer_room_follows for select to authenticated using (user_id=(select auth.uid()));
create policy "users read their own saved room items" on public.nearer_room_saved_items for select to authenticated using (user_id=(select auth.uid()));
create policy "invite participants read room admin invitations" on public.nearer_room_admin_invites for select to authenticated
 using (invited_user_id=(select auth.uid()) or invited_by=(select auth.uid()));
