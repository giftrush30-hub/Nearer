-- Harden payment fulfilment variable binding and remove any client grants on the private audit log.
revoke all on table public.nearer_room_audit_events from anon,authenticated;
create or replace function public.complete_nearer_room_payment(
 p_reference text,p_user_id uuid,p_provider_transaction_id text,p_amount numeric,p_currency text,p_metadata jsonb default '{}'::jsonb
) returns jsonb language plpgsql security definer set search_path=public as $$
declare
 tx public.nearer_room_payments%rowtype;
 product public.nearer_room_products%rowtype;
 v_product_key text;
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
 v_product_key:=coalesce(tx.metadata->>'product_key','');
 select * into product from public.nearer_room_products p where p.product_key=v_product_key;
 if not found then raise exception 'ROOM_PRODUCT_NOT_FOUND'; end if;
 if product.purpose<>tx.purpose then raise exception 'ROOM_PAYMENT_PRODUCT_PURPOSE_MISMATCH'; end if;
 update public.nearer_room_payments set payment_status='SUCCESS',provider_transaction_id=p_provider_transaction_id,
  verified_at=now(),metadata=coalesce(p_metadata,'{}'::jsonb)||coalesce(tx.metadata,'{}'::jsonb) where id=tx.id;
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
