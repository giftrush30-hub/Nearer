do $$
declare state_id uuid; legacy_id uuid; source_id uuid; source_meta jsonb; pair record;
begin
 select id into state_id from public.nearer_room_locations where level='STATE' and metadata->>'source_id'='NG025' limit 1;
 if state_id is null then raise exception 'LAGOS_STATE_SOURCE_ID_NOT_FOUND'; end if;
 for pair in select * from (values
  ('Ibeju-Lekki','Ibeju/Lekki','ibejulekki-ng025009','NG025009'),
  ('Ifako-Ijaiye','Ifako-Ijaye','ifako-ijaye-ng025010','NG025010')
 ) as p(legacy_name,source_name,source_slug,source_id)
 loop
  select id into legacy_id from public.nearer_room_locations where parent_id=state_id and level='LGA' and name=pair.legacy_name limit 1;
  select id,metadata into source_id,source_meta from public.nearer_room_locations where parent_id=state_id and level='LGA' and metadata->>'source_id'=pair.source_id limit 1;
  if legacy_id is not null and source_id is not null and legacy_id<>source_id then
   update public.nearer_rooms set location_id=legacy_id where location_id=source_id;
   update public.nearer_room_opportunities set location_id=legacy_id where location_id=source_id;
   update public.nearer_room_campaigns set target_location_id=legacy_id where target_location_id=source_id;
   update public.nearer_room_locations set parent_id=legacy_id where parent_id=source_id;
   delete from public.nearer_room_locations where id=source_id;
   update public.nearer_room_locations set name=pair.source_name,slug=pair.source_slug,
    source_name='Open Admin Data Nigeria Administrative Divisions (CC-BY-4.0)',source_updated_at='2026-06-01 00:00:00+00',
    metadata=coalesce(metadata,'{}'::jsonb)||coalesce(source_meta,'{}'::jsonb)||jsonb_build_object('legacy_name',pair.legacy_name,'aliases',jsonb_build_array(pair.legacy_name))
    where id=legacy_id;
  end if;
 end loop;
end $$;