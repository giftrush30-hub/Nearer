-- Atomic room ownership transfer: keep the room owner pointer and membership roles in sync.
create or replace function public.transfer_nearer_room_ownership(
 p_room_id uuid,p_current_owner_id uuid,p_new_owner_id uuid
) returns jsonb language plpgsql security definer set search_path=public as $$
declare
 v_room public.nearer_rooms%rowtype;
 v_current public.nearer_room_memberships%rowtype;
 v_target public.nearer_room_memberships%rowtype;
begin
 if p_current_owner_id=p_new_owner_id then raise exception 'CANNOT_TRANSFER_TO_SELF'; end if;
 select * into v_room from public.nearer_rooms where id=p_room_id for update;
 if not found or v_room.status<>'ACTIVE' then raise exception 'ROOM_NOT_ACTIVE'; end if;
 if v_room.owner_user_id<>p_current_owner_id then raise exception 'ROOM_OWNER_REQUIRED'; end if;
 select * into v_current from public.nearer_room_memberships where room_id=p_room_id and user_id=p_current_owner_id for update;
 if not found or v_current.role<>'OWNER' or v_current.member_status<>'ACTIVE' then raise exception 'ROOM_OWNER_REQUIRED'; end if;
 select * into v_target from public.nearer_room_memberships where room_id=p_room_id and user_id=p_new_owner_id for update;
 if not found or v_target.member_status not in ('ACTIVE','MUTED') then raise exception 'TARGET_MUST_BE_AN_ACTIVE_MEMBER'; end if;
 update public.nearer_room_memberships set role='ADMIN' where id=v_current.id;
 update public.nearer_room_memberships set role='OWNER',member_status='ACTIVE' where id=v_target.id;
 update public.nearer_rooms set owner_user_id=p_new_owner_id,updated_at=now() where id=p_room_id;
 insert into public.nearer_room_audit_events(room_id,actor_user_id,event_type,details)
 values(p_room_id,p_current_owner_id,'OWNERSHIP_TRANSFERRED',jsonb_build_object('previous_owner_id',p_current_owner_id,'new_owner_id',p_new_owner_id));
 return jsonb_build_object('ok',true,'room_id',p_room_id,'new_owner_user_id',p_new_owner_id);
end; $$;
revoke all on function public.transfer_nearer_room_ownership(uuid,uuid,uuid) from public,anon,authenticated;
grant execute on function public.transfer_nearer_room_ownership(uuid,uuid,uuid) to service_role;
