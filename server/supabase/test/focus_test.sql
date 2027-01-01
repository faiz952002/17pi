-- Focus rooms: server-counted minutes only, no writing minutes directly, host-only start, leaderboard of follows.
\set ON_ERROR_STOP 0
\set QUIET 1
\pset format unaligned
\pset tuples_only on
create table if not exists public.results4 (name text, ok boolean);
grant insert, select on public.results4 to authenticated;
insert into auth.users values ('30000000-0000-0000-0000-000000000001'),('30000000-0000-0000-0000-000000000002'),('30000000-0000-0000-0000-000000000003') on conflict do nothing;
\set A '30000000-0000-0000-0000-000000000001'
\set B '30000000-0000-0000-0000-000000000002'
\set C '30000000-0000-0000-0000-000000000003'
set role authenticated;
select set_config('request.jwt.claim.sub', :'A', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'A', 'fa_one', 'Fa One', true);
select set_config('request.jwt.claim.sub', :'B', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'B', 'fa_two', 'Fa Two', true);
select set_config('request.jwt.claim.sub', :'C', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'C', 'fa_three', 'Fa Three', true);

select set_config('request.jwt.claim.sub', :'A', false);
select set_config('t.code', focus_room_create('Physics group', 25), false);
insert into results4 select 'Room code has 6 letters', current_setting('t.code') ~ '^[A-Z2-9]{6}$';
do $$ begin insert into focus_minutes (user_id, minutes) values (auth.uid(), 500); insert into results4 values ('Cannot write minutes directly', false); exception when others then insert into results4 values ('Cannot write minutes directly', true); end $$;
do $$ begin perform * from focus_rooms; insert into results4 values ('Cannot read rooms table directly', false); exception when others then insert into results4 values ('Cannot read rooms table directly', true); end $$;
do $$ begin perform focus_room_create('x', 500); insert into results4 values ('Room length capped', false); exception when others then insert into results4 values ('Room length capped', true); end $$;

select set_config('request.jwt.claim.sub', :'B', false);
select set_config('t.room', focus_room_join(lower(current_setting('t.code')))::text, false);
insert into results4 select 'Join with code (any case)', current_setting('t.room')::bigint > 0;
do $$ begin perform focus_room_start(current_setting('t.room')::bigint); insert into results4 values ('Only host starts', false); exception when others then insert into results4 values ('Only host starts', true); end $$;
select set_config('request.jwt.claim.sub', :'C', false);
do $$ begin perform focus_room_state(current_setting('t.room')::bigint); insert into results4 values ('Outsider cannot see room', false); exception when others then insert into results4 values ('Outsider cannot see room', true); end $$;

select set_config('request.jwt.claim.sub', :'A', false);
select focus_room_start(current_setting('t.room')::bigint);
insert into results4 select 'State shows 2 members', json_array_length((focus_room_state(current_setting('t.room')::bigint))->'members') = 2;
-- pretend 40 minutes passed
reset role;
update focus_rooms set started_at = now() - interval '40 minutes' where id = current_setting('t.room')::bigint;
update focus_room_members set joined_at = now() - interval '1 hour' where room_id = current_setting('t.room')::bigint;
set role authenticated;
select set_config('request.jwt.claim.sub', :'B', false);
select focus_room_state(current_setting('t.room')::bigint);
select focus_room_state(current_setting('t.room')::bigint);
insert into results4 select 'Finished run counted once, capped at room length', ((focus_leaderboard())->0->>'minutes')::int = 25;
select focus_room_leave(current_setting('t.room')::bigint);
insert into results4 select 'Leaving after counting adds nothing', ((focus_leaderboard())->0->>'minutes')::int = 25;
select set_config('t.room', focus_room_join(current_setting('t.code'))::text, false);
insert into results4 select 'Rejoining mid-run earns nothing', focus_room_leave(current_setting('t.room')::bigint) = 0;

select set_config('request.jwt.claim.sub', :'A', false);
insert into results4 select 'Host counted too', focus_room_leave(current_setting('t.room')::bigint) = 25;
insert into follows (followee) values (:'B');
insert into results4 select 'Leaderboard: me and people I follow', json_array_length(focus_leaderboard()) = 2;
insert into results4 select 'Leaderboard has no one I do not follow', not (focus_leaderboard())::text like '%fa_three%';
insert into results4 select 'Empty room deleted', json_array_length(focus_my_rooms()) = 0;

-- early stop: 10 real minutes count as 10
select set_config('t.code', focus_room_create('Maths', 50), false);
select set_config('t.room', (focus_my_rooms())->0->>'id', false);
select focus_room_start(current_setting('t.room')::bigint);
reset role;
update focus_rooms set started_at = now() - interval '10 minutes 30 seconds' where id = current_setting('t.room')::bigint;
update focus_room_members set joined_at = now() - interval '1 hour' where room_id = current_setting('t.room')::bigint;
set role authenticated;
select set_config('request.jwt.claim.sub', :'A', false);
insert into results4 select 'Early leave counts real minutes', focus_room_leave(current_setting('t.room')::bigint) = 10;
insert into results4 select 'Week total adds up', ((focus_leaderboard())->0->>'minutes')::int = 35;

select set_config('request.jwt.claim.sub', :'C', false);
do $$ begin perform focus_room_join('ZZZZZZ'); insert into results4 values ('Unknown code refused', false); exception when others then insert into results4 values ('Unknown code refused', true); end $$;
reset role;
select (case when ok then 'PASS ' else 'FAIL ' end) || name from results4;
select 'TOTAL ' || count(*) || ', FAILED ' || count(*) filter (where not ok) from results4;
