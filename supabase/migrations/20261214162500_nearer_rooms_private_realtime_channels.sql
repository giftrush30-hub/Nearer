-- Private, membership-authorized realtime topics for NeaRer Rooms.
-- Do not alter/create objects in the locked realtime schema; only define RLS policies on realtime.messages.
drop policy if exists "nearer room members receive private broadcasts" on realtime.messages;
create policy "nearer room members receive private broadcasts"
on realtime.messages
for select
to authenticated
using (
  extension in ('broadcast','presence')
  and exists (
    select 1
    from public.nearer_room_memberships m
    where m.user_id = (select auth.uid())
      and m.member_status in ('ACTIVE','MUTED')
      and realtime.topic() = 'nearer-room:' || m.room_id::text
  )
);

drop policy if exists "active nearer room members publish transient broadcasts" on realtime.messages;
create policy "active nearer room members publish transient broadcasts"
on realtime.messages
for insert
to authenticated
with check (
  extension = 'broadcast'
  and event in ('typing','reaction')
  and exists (
    select 1
    from public.nearer_room_memberships m
    where m.user_id = (select auth.uid())
      and m.member_status = 'ACTIVE'
      and realtime.topic() = 'nearer-room:' || m.room_id::text
  )
);

drop policy if exists "nearer room members publish presence" on realtime.messages;
create policy "nearer room members publish presence"
on realtime.messages
for insert
to authenticated
with check (
  extension = 'presence'
  and exists (
    select 1
    from public.nearer_room_memberships m
    where m.user_id = (select auth.uid())
      and m.member_status in ('ACTIVE','MUTED')
      and realtime.topic() = 'nearer-room:' || m.room_id::text
  )
);

create or replace function public.broadcast_nearer_room_message()
returns trigger
language plpgsql
security invoker
set search_path = ''
as $$
begin
  perform realtime.send(
    payload => jsonb_build_object(
      'id', new.id,
      'room_id', new.room_id,
      'sender_user_id', new.sender_user_id,
      'message_type', new.message_type,
      'body', new.body,
      'reply_to_message_id', new.reply_to_message_id,
      'created_at', new.created_at
    ),
    event => 'message_created',
    topic => 'nearer-room:' || new.room_id::text,
    private => true
  );
  return new;
end;
$$;

revoke all on function public.broadcast_nearer_room_message() from public, anon, authenticated;
grant execute on function public.broadcast_nearer_room_message() to service_role;

drop trigger if exists nearer_room_message_broadcast on public.nearer_room_messages;
create trigger nearer_room_message_broadcast
after insert on public.nearer_room_messages
for each row
execute function public.broadcast_nearer_room_message();

-- Release requirement: set Realtime "Allow public access" to OFF and subscribe from Android
-- with private=true. RLS is not a substitute for matching private channel configuration.
