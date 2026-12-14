-- Separate public directory/session rows from private legal, payment, moderation and provider data.
create table public.nearer_room_organisation_private (
 organisation_id uuid primary key references public.nearer_room_organisations(id) on delete cascade,
 owner_user_id uuid not null references auth.users(id) on delete restrict,
 legal_name text not null,
 registration_payment_status text not null default 'UNPAID' check (registration_payment_status in ('UNPAID','PENDING','PAID','REFUNDED')),
 reviewed_by uuid references auth.users(id) on delete set null,
 reviewed_at timestamptz, review_note_private text, private_contact_email text,
 created_at timestamptz not null default now(), updated_at timestamptz not null default now()
);
insert into public.nearer_room_organisation_private
 (organisation_id,owner_user_id,legal_name,registration_payment_status,reviewed_by,reviewed_at,review_note_private,private_contact_email,created_at,updated_at)
select id,owner_user_id,legal_name,registration_payment_status,reviewed_by,reviewed_at,review_note_private,public_contact_email,created_at,updated_at
from public.nearer_room_organisations on conflict (organisation_id) do nothing;

create table public.nearer_room_campaign_private (
 campaign_id uuid primary key references public.nearer_room_campaigns(id) on delete cascade,
 owner_user_id uuid not null references auth.users(id) on delete restrict,
 budget numeric(14,2) not null check (budget>0), paid_at timestamptz,
 approved_by uuid references auth.users(id) on delete set null, private_review_note text,
 created_at timestamptz not null default now()
);
insert into public.nearer_room_campaign_private(campaign_id,owner_user_id,budget,paid_at,approved_by)
select id,owner_user_id,budget,paid_at,approved_by from public.nearer_room_campaigns
on conflict (campaign_id) do nothing;

create table public.nearer_room_live_session_private (
 live_session_id uuid primary key references public.nearer_room_live_sessions(id) on delete cascade,
 media_provider text, provider_room_key text, host_user_id uuid references auth.users(id) on delete set null,
 provider_metadata jsonb not null default '{}'::jsonb, created_at timestamptz not null default now()
);
insert into public.nearer_room_live_session_private(live_session_id,media_provider,provider_room_key,host_user_id,provider_metadata)
select id,media_provider,provider_room_key,host_user_id,metadata from public.nearer_room_live_sessions
on conflict (live_session_id) do nothing;

create table public.nearer_room_verification_document_reviews (
 document_id uuid primary key references public.nearer_room_verification_documents(id) on delete cascade,
 reviewed_by uuid references auth.users(id) on delete set null, private_review_note text,
 created_at timestamptz not null default now()
);
insert into public.nearer_room_verification_document_reviews(document_id,reviewed_by,private_review_note)
select id,reviewed_by,private_review_note from public.nearer_room_verification_documents
on conflict (document_id) do nothing;

drop policy if exists "organisation owner can read document review metadata" on public.nearer_room_verification_documents;
drop policy if exists "verified organisation directory and owner read" on public.nearer_room_organisations;
drop policy if exists "active paid approved campaigns and owner read" on public.nearer_room_campaigns;

alter table public.nearer_room_organisations
 drop column owner_user_id, drop column legal_name, drop column registration_payment_status,
 drop column reviewed_at, drop column reviewed_by, drop column review_note_private,
 drop column public_contact_email;
create policy "verified organisation directory read" on public.nearer_room_organisations
 for select to authenticated using (verification_status='APPROVED');

revoke all on table public.nearer_room_verification_documents from anon,authenticated;

alter table public.nearer_room_campaigns
 drop column owner_user_id, drop column budget, drop column paid_at, drop column approved_by;
create policy "active campaign placements read" on public.nearer_room_campaigns
 for select to authenticated using (status='ACTIVE' and approved_at is not null and now()>=starts_at and now()<ends_at);

alter table public.nearer_room_live_sessions
 drop column media_provider, drop column provider_room_key, drop column host_user_id, drop column metadata;

do $$
declare t text;
begin
 foreach t in array array['nearer_room_organisation_private','nearer_room_campaign_private','nearer_room_live_session_private','nearer_room_verification_document_reviews'] loop
  execute format('alter table public.%I enable row level security',t);
  execute format('revoke all on table public.%I from anon,authenticated',t);
  execute format('grant all on table public.%I to service_role',t);
 end loop;
end $$;
