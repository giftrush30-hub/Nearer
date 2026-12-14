
create unique index if not exists nearer_rooms_one_official_room_per_organisation
 on public.nearer_rooms(organisation_id)
 where room_kind='OFFICIAL_ORGANISATION' and organisation_id is not null;

create or replace function public.review_nearer_room_document(
 p_document_id uuid,p_reviewer_id uuid,p_decision text,p_private_note text default null
) returns jsonb language plpgsql security definer set search_path=public as $$
declare v_doc public.nearer_room_verification_documents%rowtype; v_founder public.users%rowtype; v_status text;
begin
 select * into v_founder from public.users where id=p_reviewer_id;
 if not found or not v_founder.is_verified_founder or v_founder.account_status<>'ACTIVE' or v_founder.is_suspended then raise exception 'FOUNDER_ACCESS_REQUIRED'; end if;
 if p_decision not in ('APPROVE','REJECT') then raise exception 'INVALID_DOCUMENT_DECISION'; end if;
 select * into v_doc from public.nearer_room_verification_documents where id=p_document_id for update;
 if not found then raise exception 'VERIFICATION_DOCUMENT_NOT_FOUND'; end if;
 if v_doc.review_status not in ('PENDING','REJECTED') then raise exception 'DOCUMENT_ALREADY_FINALIZED'; end if;
 v_status:=case when p_decision='APPROVE' then 'APPROVED' else 'REJECTED' end;
 update public.nearer_room_verification_documents set review_status=v_status,reviewed_by=p_reviewer_id,reviewed_at=now(),private_review_note=nullif(btrim(coalesce(p_private_note,'')),'') where id=p_document_id;
 insert into public.nearer_room_verification_document_reviews(document_id,reviewed_by,private_review_note) values(p_document_id,p_reviewer_id,nullif(btrim(coalesce(p_private_note,'')),''));
 update public.nearer_room_organisation_private set reviewed_by=p_reviewer_id,reviewed_at=now(),review_note_private=nullif(btrim(coalesce(p_private_note,'')),'') where organisation_id=v_doc.organisation_id;
 insert into public.nearer_room_audit_events(organisation_id,actor_user_id,event_type,details) values(v_doc.organisation_id,p_reviewer_id,'VERIFICATION_DOCUMENT_'||v_status,jsonb_build_object('document_id',p_document_id,'decision',p_decision));
 return jsonb_build_object('ok',true,'document_id',p_document_id,'review_status',v_status);
end; $$;
revoke all on function public.review_nearer_room_document(uuid,uuid,text,text) from public,anon,authenticated;
grant execute on function public.review_nearer_room_document(uuid,uuid,text,text) to service_role;

create or replace function public.review_nearer_room_organisation(
 p_organisation_id uuid,p_reviewer_id uuid,p_decision text,p_private_note text default null
) returns jsonb language plpgsql security definer set search_path=public as $$
declare
 v_org public.nearer_room_organisations%rowtype; v_private public.nearer_room_organisation_private%rowtype;
 v_founder public.users%rowtype; v_room_id uuid; v_location_id uuid; v_scope text; v_category text;
 v_description text; v_room_slug text; v_room_name text; v_docs_approved integer; v_docs_pending integer;
begin
 select * into v_founder from public.users where id=p_reviewer_id;
 if not found or not v_founder.is_verified_founder or v_founder.account_status<>'ACTIVE' or v_founder.is_suspended then raise exception 'FOUNDER_ACCESS_REQUIRED'; end if;
 if p_decision not in ('APPROVE','REJECT') then raise exception 'INVALID_ORGANISATION_DECISION'; end if;
 select * into v_org from public.nearer_room_organisations where id=p_organisation_id for update;
 if not found then raise exception 'ORGANISATION_NOT_FOUND'; end if;
 select * into v_private from public.nearer_room_organisation_private where organisation_id=p_organisation_id for update;
 if not found then raise exception 'ORGANISATION_PRIVATE_RECORD_NOT_FOUND'; end if;
 if p_decision='REJECT' then
  update public.nearer_room_organisations set verification_status='REJECTED',updated_at=now() where id=p_organisation_id;
  update public.nearer_room_organisation_private set reviewed_by=p_reviewer_id,reviewed_at=now(),review_note_private=nullif(btrim(coalesce(p_private_note,'')),'') where organisation_id=p_organisation_id;
  update public.nearer_rooms set status='SUSPENDED',is_public=false,updated_at=now() where organisation_id=p_organisation_id and room_kind='OFFICIAL_ORGANISATION';
  insert into public.nearer_room_audit_events(organisation_id,actor_user_id,event_type,details) values(p_organisation_id,p_reviewer_id,'OFFICIAL_ORGANISATION_REJECTED',jsonb_build_object('reason',p_private_note));
  return jsonb_build_object('ok',true,'verification_status','REJECTED');
 end if;
 if v_private.registration_payment_status<>'PAID' then raise exception 'OFFICIAL_REGISTRATION_PAYMENT_REQUIRED'; end if;
 select count(*) filter(where review_status='APPROVED'),count(*) filter(where review_status='PENDING') into v_docs_approved,v_docs_pending from public.nearer_room_verification_documents where organisation_id=p_organisation_id;
 if v_docs_approved<1 then raise exception 'APPROVED_VERIFICATION_DOCUMENT_REQUIRED'; end if;
 if v_docs_pending>0 then raise exception 'PENDING_DOCUMENT_REVIEW_EXISTS'; end if;
 select id into v_location_id from public.nearer_room_locations where level='COUNTRY' and (country_code=upper(v_org.country) or lower(name)=lower(v_org.country)) limit 1;
 v_scope:=case when v_location_id is null then 'GLOBAL' else 'COUNTRY' end;
 v_category:=case v_org.organisation_type when 'CHURCH' then 'Faith & Spirituality' when 'SCHOOL' then 'School & Campus' when 'UNIVERSITY' then 'School & Campus' when 'INSTITUTION' then 'School & Campus' when 'NGO' then 'Community Help' else 'Business' end;
 v_room_slug:='official-'||v_org.slug; v_room_name:=v_org.public_name;
 v_description:='Official verified '||lower(replace(v_org.organisation_type,'_',' '))||' community on NeaRer. Follow official updates, programmes and public conversations.';
 select id into v_room_id from public.nearer_rooms where organisation_id=p_organisation_id and room_kind='OFFICIAL_ORGANISATION' limit 1 for update;
 if v_room_id is null then
  insert into public.nearer_rooms(slug,name,description,category,room_kind,status,is_public,audience_scope,owner_user_id,location_id,organisation_id,metadata)
  values(v_room_slug,v_room_name,v_description,v_category,'OFFICIAL_ORGANISATION','ACTIVE',true,v_scope,v_private.owner_user_id,v_location_id,p_organisation_id,jsonb_build_object('verified_organisation',true)) returning id into v_room_id;
 else
  update public.nearer_rooms set name=v_room_name,description=v_description,category=v_category,status='ACTIVE',is_public=true,owner_user_id=v_private.owner_user_id,location_id=v_location_id,audience_scope=v_scope,updated_at=now() where id=v_room_id;
 end if;
 insert into public.nearer_room_memberships(room_id,user_id,role,member_status) values(v_room_id,v_private.owner_user_id,'OWNER','ACTIVE')
 on conflict(room_id,user_id) do update set role='OWNER',member_status='ACTIVE';
 update public.nearer_room_organisations set verification_status='APPROVED',verified_at=now(),updated_at=now(),metadata=coalesce(metadata,'{}'::jsonb)||jsonb_build_object('official_room_id',v_room_id,'verified_by',p_reviewer_id) where id=p_organisation_id;
 update public.nearer_room_organisation_private set reviewed_by=p_reviewer_id,reviewed_at=now(),review_note_private=nullif(btrim(coalesce(p_private_note,'')),'') where organisation_id=p_organisation_id;
 insert into public.nearer_room_audit_events(room_id,organisation_id,actor_user_id,event_type,details) values(v_room_id,p_organisation_id,p_reviewer_id,'OFFICIAL_ORGANISATION_APPROVED',jsonb_build_object('public_name',v_org.public_name,'owner_user_id',v_private.owner_user_id));
 return jsonb_build_object('ok',true,'verification_status','APPROVED','room_id',v_room_id);
end; $$;
revoke all on function public.review_nearer_room_organisation(uuid,uuid,text,text) from public,anon,authenticated;
grant execute on function public.review_nearer_room_organisation(uuid,uuid,text,text) to service_role;
