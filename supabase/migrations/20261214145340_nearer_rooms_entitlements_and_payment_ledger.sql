-- Paid Rooms entitlements, inactive product catalogue, membership counts and idempotent payment fulfilment.
create table public.nearer_room_products (
 product_key text primary key,
 purpose text not null check (purpose in ('ROOM_CREATION','ADMIN_SUBSCRIPTION','MULTI_ROOM_LICENSE','OFFICIAL_REGISTRATION','ROOM_PROMOTION','EVENT_TICKET','STAR_PURCHASE')),
 title text not null, description text not null default '',
 amount numeric(14,2) not null default 0 check (amount>=0),
 currency text not null default 'NGN', duration_days integer,
 room_creation_active boolean not null default false,
 max_rooms integer not null default 0 check (max_rooms>=0),
 premium_admin boolean not null default false, multi_room boolean not null default false,
 promotion_credits integer not null default 0 check (promotion_credits>=0),
 stars_amount bigint not null default 0 check (stars_amount>=0),
 active boolean not null default false,
 created_at timestamptz not null default now(), updated_at timestamptz not null default now(),
 metadata jsonb not null default '{}'::jsonb
);
create table public.nearer_room_entitlements (
 id uuid primary key default gen_random_uuid(),
 user_id uuid not null references auth.users(id) on delete cascade,
 product_key text not null references public.nearer_room_products(product_key) on delete restrict,
 status text not null default 'ACTIVE' check (status in ('ACTIVE','EXPIRED','CANCELLED','REVOKED')),
 starts_at timestamptz not null default now(), ends_at timestamptz,
 room_creation_active boolean not null default false,
 max_rooms integer not null default 0 check (max_rooms>=0),
 premium_admin boolean not null default false, multi_room boolean not null default false,
 promotion_credits integer not null default 0 check (promotion_credits>=0),
 source_payment_id uuid unique references public.nearer_room_payments(id) on delete restrict,
 created_at timestamptz not null default now(), metadata jsonb not null default '{}'::jsonb
);
create index nearer_room_entitlements_user_idx on public.nearer_room_entitlements(user_id,status,ends_at desc);

insert into public.nearer_room_products
 (product_key,purpose,title,description,amount,currency,duration_days,room_creation_active,max_rooms,premium_admin,multi_room,promotion_credits,stars_amount,active)
values
 ('ROOM_CREATOR_SINGLE','ROOM_CREATION','Public Room Creator','Creation entitlement for one public member-created room.',0,'NGN',30,true,1,false,false,0,0,false),
 ('ROOM_CREATOR_MULTI','MULTI_ROOM_LICENSE','Multi-Room Creator','Creation entitlement for multiple public rooms.',0,'NGN',30,true,5,false,true,0,0,false),
 ('ROOM_ADMIN_PREMIUM','ADMIN_SUBSCRIPTION','Premium Room Administration','Advanced room administration and multiple administrator tools.',0,'NGN',30,false,0,true,false,0,0,false),
 ('OFFICIAL_ORGANISATION_REGISTRATION','OFFICIAL_REGISTRATION','Official Organisation Registration','Identity verification and official organisation room registration.',0,'NGN',null,false,0,false,false,0,0,false),
 ('ROOM_PROMOTION_LOCAL','ROOM_PROMOTION','Local Room Promotion','Promoted placement in a selected local community.',0,'NGN',7,false,0,false,false,1,0,false),
 ('ROOM_PROMOTION_NATIONAL','ROOM_PROMOTION','National Room Promotion','Promoted placement across a selected country.',0,'NGN',7,false,0,false,false,1,0,false),
 ('ROOM_STARS_500','STAR_PURCHASE','500 NeaRer Stars','Virtual currency for eligible gifts and room appreciation.',0,'NGN',null,false,0,false,false,0,500,false),
 ('ROOM_STARS_2000','STAR_PURCHASE','2,000 NeaRer Stars','Virtual currency for eligible gifts and room appreciation.',0,'NGN',null,false,0,false,false,0,2000,false)
on conflict (product_key) do nothing;

alter table public.nearer_room_products enable row level security;
alter table public.nearer_room_entitlements enable row level security;
revoke all on table public.nearer_room_products from anon,authenticated;
revoke all on table public.nearer_room_entitlements from anon,authenticated;
grant all on table public.nearer_room_products to service_role;
grant all on table public.nearer_room_entitlements to service_role;
grant select on table public.nearer_room_entitlements to authenticated;
create policy "users read their own room entitlements" on public.nearer_room_entitlements
 for select to authenticated using (user_id=(select auth.uid()));

create or replace function public.nearer_room_membership_count_sync()
returns trigger language plpgsql security definer set search_path=public as $$
declare old_active boolean:=false; new_active boolean:=false;
begin
 if tg_op<>'INSERT' then old_active:=old.member_status in ('ACTIVE','MUTED'); end if;
 if tg_op<>'DELETE' then new_active:=new.member_status in ('ACTIVE','MUTED'); end if;
 if tg_op='INSERT' and new_active then
  update public.nearer_rooms set member_count=member_count+1,updated_at=now() where id=new.room_id; return new;
 elsif tg_op='DELETE' and old_active then
  update public.nearer_rooms set member_count=greatest(0,member_count-1),updated_at=now() where id=old.room_id; return old;
 elsif tg_op='UPDATE' and old.room_id=new.room_id and old_active is distinct from new_active then
  update public.nearer_rooms set member_count=greatest(0,member_count+case when new_active then 1 else -1 end),updated_at=now() where id=new.room_id; return new;
 elsif tg_op='UPDATE' and old.room_id<>new.room_id then
  if old_active then update public.nearer_rooms set member_count=greatest(0,member_count-1),updated_at=now() where id=old.room_id; end if;
  if new_active then update public.nearer_rooms set member_count=member_count+1,updated_at=now() where id=new.room_id; end if;
  return new;
 end if;
 if tg_op='DELETE' then return old; end if;
 return new;
end; $$;
revoke all on function public.nearer_room_membership_count_sync() from public,anon,authenticated;
create trigger nearer_room_membership_count_sync
after insert or update of member_status,room_id or delete on public.nearer_room_memberships
for each row execute function public.nearer_room_membership_count_sync();

create or replace function public.complete_nearer_room_payment(
 p_reference text,p_user_id uuid,p_provider_transaction_id text,p_amount numeric,p_currency text,p_metadata jsonb default '{}'::jsonb
) returns jsonb language plpgsql security definer set search_path=public as $$
declare
 tx public.nearer_room_payments%rowtype;
 product public.nearer_room_products%rowtype;
 product_key text;
 existing_tx uuid;
begin
 if nullif(btrim(coalesce(p_reference,'')),'') is null or nullif(btrim(coalesce(p_provider_transaction_id,'')),'') is null then
  raise exception 'PAYMENT_REFERENCE_OR_TRANSACTION_ID_REQUIRED';
 end if;
 select * into tx from public.nearer_room_payments where reference=p_reference for update;
 if not found then raise exception 'ROOM_PAYMENT_NOT_FOUND'; end if;
 if tx.user_id<>p_user_id then raise exception 'ROOM_PAYMENT_USER_MISMATCH'; end if;
 if tx.payment_status='SUCCESS' then
  if coalesce(tx.provider_transaction_id,'')=p_provider_transaction_id then return jsonb_build_object('ok',true,'already_processed',true,'reference',p_reference); end if;
  raise exception 'ROOM_PAYMENT_ALREADY_PROCESSED';
 end if;
 if tx.payment_status not in ('INITIALIZED','PENDING') then raise exception 'ROOM_PAYMENT_NOT_PENDING'; end if;
 if tx.amount<>p_amount or upper(tx.currency)<>upper(p_currency) then raise exception 'ROOM_PAYMENT_AMOUNT_OR_CURRENCY_MISMATCH'; end if;
 select id into existing_tx from public.nearer_room_payments where provider_transaction_id=p_provider_transaction_id and reference<>p_reference limit 1;
 if found then raise exception 'PAYSTACK_TRANSACTION_REUSED'; end if;
 product_key:=coalesce(tx.metadata->>'product_key','');
 select * into product from public.nearer_room_products where product_key=product_key;
 if not found then raise exception 'ROOM_PRODUCT_NOT_FOUND'; end if;
 if product.purpose<>tx.purpose then raise exception 'ROOM_PAYMENT_PRODUCT_PURPOSE_MISMATCH'; end if;
 update public.nearer_room_payments set payment_status='SUCCESS',provider_transaction_id=p_provider_transaction_id,
  verified_at=now(),metadata=coalesce(tx.metadata,'{}'::jsonb)||coalesce(p_metadata,'{}'::jsonb) where id=tx.id;
 if tx.purpose in ('ROOM_CREATION','ADMIN_SUBSCRIPTION','MULTI_ROOM_LICENSE') then
  insert into public.nearer_room_entitlements(user_id,product_key,status,starts_at,ends_at,room_creation_active,max_rooms,premium_admin,multi_room,promotion_credits,source_payment_id,metadata)
  values(p_user_id,product.product_key,'ACTIVE',now(),
   case when product.duration_days is null then null else now()+make_interval(days=>product.duration_days) end,
   product.room_creation_active,product.max_rooms,product.premium_admin,product.multi_room,product.promotion_credits,tx.id,
   jsonb_build_object('payment_reference',p_reference))
  on conflict(source_payment_id) do nothing;
 elsif tx.purpose='OFFICIAL_REGISTRATION' then
  if tx.organisation_id is null then raise exception 'ORGANISATION_REQUIRED_FOR_REGISTRATION'; end if;
  update public.nearer_room_organisation_private set registration_payment_status='PAID',updated_at=now()
   where organisation_id=tx.organisation_id and owner_user_id=p_user_id;
  if not found then raise exception 'ORGANISATION_OWNER_MISMATCH'; end if;
 elsif tx.purpose='ROOM_PROMOTION' then
  if tx.room_id is null then raise exception 'ROOM_REQUIRED_FOR_PROMOTION'; end if;
  update public.nearer_room_campaign_private set paid_at=now()
   where campaign_id=(tx.metadata->>'campaign_id')::uuid and owner_user_id=p_user_id;
  if not found then raise exception 'ROOM_CAMPAIGN_OWNER_MISMATCH'; end if;
  update public.nearer_room_campaigns set status=case when approved_at is not null and starts_at<=now() then 'ACTIVE' else 'SCHEDULED' end
   where id=(tx.metadata->>'campaign_id')::uuid and approved_at is not null;
 elsif tx.purpose='STAR_PURCHASE' then
  if product.stars_amount<=0 then raise exception 'STAR_PRODUCT_NOT_CONFIGURED'; end if;
  insert into public.nearer_room_star_wallets(user_id,balance) values(p_user_id,0) on conflict(user_id) do nothing;
  update public.nearer_room_star_wallets set balance=balance+product.stars_amount,updated_at=now() where user_id=p_user_id;
  insert into public.nearer_room_star_ledger(user_id,payment_id,entry_type,stars_delta,idempotency_key,metadata)
   values(p_user_id,tx.id,'PURCHASE',product.stars_amount,'ROOM_PAYMENT:'||p_reference,jsonb_build_object('product_key',product.product_key))
   on conflict(idempotency_key) do nothing;
 else raise exception 'ROOM_PAYMENT_PURPOSE_NOT_SUPPORTED_YET';
 end if;
 return jsonb_build_object('ok',true,'reference',p_reference,'purpose',tx.purpose,'product_key',product.product_key);
end; $$;
revoke all on function public.complete_nearer_room_payment(text,uuid,text,numeric,text,jsonb) from public,anon,authenticated;
grant execute on function public.complete_nearer_room_payment(text,uuid,text,numeric,text,jsonb) to service_role;
