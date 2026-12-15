-- Atomically enforce member-room ownership limits and assign the creator as OWNER.
-- The Edge Function calls this using the service-role client only after authenticating the member
-- and validating their active paid Room Creator entitlements.
create or replace function public.create_nearer_member_room(
  p_user_id uuid,
  p_slug text,
  p_name text,
  p_description text,
  p_category text,
  p_audience_scope text,
  p_location_id uuid,
  p_max_rooms integer,
  p_metadata jsonb default '{}'::jsonb
)
returns jsonb
language plpgsql
security invoker
set search_path = ''
as $$
declare
  v_owned_count integer;
  v_room public.nearer_rooms%rowtype;
begin
  if p_user_id is null or p_max_rooms is null or p_max_rooms < 1 then
    raise exception using errcode = '22023', message = 'INVALID_ROOM_CREATION_ALLOWANCE';
  end if;

  -- Serialize creates for one owner so simultaneous requests cannot exceed the licence.
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(p_user_id::text, 0));

  select count(*)::integer into v_owned_count
  from public.nearer_rooms
  where owner_user_id = p_user_id
    and room_kind = 'MEMBER_CREATED';

  if v_owned_count >= p_max_rooms then
    raise exception using errcode = 'P0001', message = 'ROOM_CREATION_LIMIT_REACHED';
  end if;

  insert into public.nearer_rooms (
    slug, name, description, category, room_kind, status, is_public,
    audience_scope, owner_user_id, location_id, metadata
  ) values (
    p_slug, p_name, coalesce(p_description, ''), p_category, 'MEMBER_CREATED',
    'ACTIVE', true, p_audience_scope, p_user_id, p_location_id,
    coalesce(p_metadata, '{}'::jsonb)
  )
  returning * into v_room;

  insert into public.nearer_room_memberships (
    room_id, user_id, role, member_status
  ) values (
    v_room.id, p_user_id, 'OWNER', 'ACTIVE'
  );

  return jsonb_build_object(
    'room', jsonb_build_object(
      'id', v_room.id,
      'slug', v_room.slug,
      'name', v_room.name,
      'description', v_room.description,
      'category', v_room.category,
      'room_kind', v_room.room_kind,
      'status', v_room.status,
      'audience_scope', v_room.audience_scope,
      'location_id', v_room.location_id,
      'member_count', v_room.member_count,
      'created_at', v_room.created_at,
      'owner_user_id', v_room.owner_user_id
    ),
    'rooms_remaining', greatest(0, p_max_rooms - v_owned_count - 1)
  );
end;
$$;

revoke all on function public.create_nearer_member_room(
  uuid, text, text, text, text, text, uuid, integer, jsonb
) from public, anon, authenticated;
grant execute on function public.create_nearer_member_room(
  uuid, text, text, text, text, text, uuid, integer, jsonb
) to service_role;
