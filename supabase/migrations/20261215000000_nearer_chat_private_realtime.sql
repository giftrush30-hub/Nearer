-- Private, membership-authorized Realtime broadcasts for Online Chats.
-- Persistent messages remain in public.messages; socket payloads contain identifiers only.
drop policy if exists "nearer chat participants receive private broadcasts" on realtime.messages;
create policy "nearer chat participants receive private broadcasts"
on realtime.messages
for select
to authenticated
using (
  extension = 'broadcast'
  and (
    (
      realtime.topic() like 'nearer-chat:%'
      and exists (
        select 1
        from public.conversations c
        where c.id = substring(realtime.topic() from length('nearer-chat:') + 1)
          and (
            c.requester_id = (select auth.uid())
            or c.helper_id = (select auth.uid())
            or exists (
              select 1
              from public.conversation_members cm
              where cm.conversation_id = c.id
                and cm.user_id = (select auth.uid())
            )
          )
      )
    )
    or
    realtime.topic() = 'nearer-chat-inbox:' || (select auth.uid())::text
  )
);

create or replace function public.broadcast_nearer_chat_message()
returns trigger
language plpgsql
security invoker
set search_path = ''
as $$
declare
  participant record;
  event_payload jsonb;
begin
  -- This entire trigger is best-effort. A broken topic lookup, permission
  -- change, missing partition or Realtime outage must never block chat writes.
  begin
    event_payload := jsonb_build_object(
    'message_id', new.id,
    'conversation_id', new.conversation_id,
    'sender_id', new.sender_id,
    'created_at', new.created_at
  );

  -- A missing daily Realtime partition or a temporary Realtime outage must
  -- never roll back the canonical chat message. The authenticated API remains
  -- the source of truth and the Android reconciliation poll recovers missed wakes.
  begin
    perform realtime.send(
      payload => event_payload,
      event => 'message_created',
      topic => 'nearer-chat:' || new.conversation_id,
      private => true
    );
  exception when others then
    raise warning 'NeaRer conversation broadcast was skipped: %', SQLERRM;
  end;

  for participant in
    select distinct member_id
    from (
      select c.requester_id as member_id
      from public.conversations c
      where c.id = new.conversation_id
      union
      select c.helper_id as member_id
      from public.conversations c
      where c.id = new.conversation_id
      union
      select cm.user_id as member_id
      from public.conversation_members cm
      where cm.conversation_id = new.conversation_id
    ) participants
    where member_id is not null
  loop
    begin
      perform realtime.send(
        payload => event_payload || jsonb_build_object('recipient_user_id', participant.member_id),
        event => 'message_created',
        topic => 'nearer-chat-inbox:' || participant.member_id::text,
        private => true
      );
    exception when others then
      raise warning 'NeaRer inbox broadcast was skipped: %', SQLERRM;
    end;
    end loop;
  exception when others then
    raise warning 'NeaRer chat broadcast trigger skipped: %', SQLERRM;
  end;

  return new;
end;
$;

revoke all on function public.broadcast_nearer_chat_message() from public, anon, authenticated;
grant execute on function public.broadcast_nearer_chat_message() to service_role;

drop trigger if exists nearer_chat_message_broadcast on public.messages;
create trigger nearer_chat_message_broadcast
after insert on public.messages
for each row
execute function public.broadcast_nearer_chat_message();

-- The Android client joins these topics as private channels; this migration does not change project-wide public-channel settings.
