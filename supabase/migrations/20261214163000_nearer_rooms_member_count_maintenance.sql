-- Keep public room member counts in sync for joins, leaves, mutes and bans.
-- SECURITY INVOKER is intentional: membership writes already come through the trusted service-role Edge Function.
create or replace function public.sync_nearer_room_member_count()
returns trigger
language plpgsql
security invoker
set search_path = ''
as $$
declare
  v_room_id uuid;
begin
  if tg_op = 'DELETE' then
    v_room_id := old.room_id;
  else
    v_room_id := new.room_id;
  end if;

  update public.nearer_rooms r
  set member_count = (
    select count(*)::bigint
    from public.nearer_room_memberships m
    where m.room_id = v_room_id
      and m.member_status in ('ACTIVE','MUTED')
  )
  where r.id = v_room_id;

  if tg_op = 'UPDATE' and old.room_id is distinct from new.room_id then
    update public.nearer_rooms r
    set member_count = (
      select count(*)::bigint
      from public.nearer_room_memberships m
      where m.room_id = old.room_id
        and m.member_status in ('ACTIVE','MUTED')
    )
    where r.id = old.room_id;
  end if;

  if tg_op = 'DELETE' then
    return old;
  end if;
  return new;
end;
$$;

revoke all on function public.sync_nearer_room_member_count() from public, anon, authenticated;
grant execute on function public.sync_nearer_room_member_count() to service_role;

drop trigger if exists nearer_room_membership_count_sync on public.nearer_room_memberships;
create trigger nearer_room_membership_count_sync
after insert or update or delete on public.nearer_room_memberships
for each row
execute function public.sync_nearer_room_member_count();

update public.nearer_rooms r
set member_count = (
  select count(*)::bigint
  from public.nearer_room_memberships m
  where m.room_id = r.id
    and m.member_status in ('ACTIVE','MUTED')
);
