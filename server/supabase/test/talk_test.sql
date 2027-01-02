-- Messages and calls: only mutual followers, private to the two people, host-side call states, blocks respected.
\set ON_ERROR_STOP 0
\set QUIET 1
\pset format unaligned
\pset tuples_only on
create table if not exists public.results5 (name text, ok boolean);
grant insert, select on public.results5 to authenticated;
insert into auth.users values ('40000000-0000-0000-0000-000000000001'),('40000000-0000-0000-0000-000000000002'),('40000000-0000-0000-0000-000000000003') on conflict do nothing;
\set A '40000000-0000-0000-0000-000000000001'
\set B '40000000-0000-0000-0000-000000000002'
\set C '40000000-0000-0000-0000-000000000003'
create or replace function public.refused(q text) returns boolean language plpgsql as $$ begin execute q; return false; exception when others then return true; end $$;
set role authenticated;
select set_config('request.jwt.claim.sub', :'A', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'A', 'ta_one', 'Ta One', true);
select set_config('request.jwt.claim.sub', :'B', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'B', 'ta_two', 'Ta Two', true);
select set_config('request.jwt.claim.sub', :'C', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'C', 'ta_three', 'Ta Three', true);

select set_config('request.jwt.claim.sub', :'A', false);
insert into follows (followee) values (:'B');
insert into results5 select 'One-way follow cannot message', refused(format('select dm_send(%L, %L)', :'B', 'hi'));
insert into results5 select 'One-way follow cannot call', refused(format('select call_start(%L, true, %L)', :'B', 'sdp'));
select set_config('request.jwt.claim.sub', :'B', false);
insert into follows (followee) values (:'A');
select set_config('request.jwt.claim.sub', :'A', false);
insert into results5 select 'Mutual follow can message', dm_send(:'B', '  salaam  ') > 0;
insert into results5 select 'Empty message refused', refused(format('select dm_send(%L, %L)', :'B', '   '));
insert into results5 select 'Table not readable directly', refused('select * from direct_messages');
insert into results5 select 'Calls table not readable directly', refused('select * from calls');
insert into results5 select 'Push tokens not readable', refused('select * from push_tokens');
insert into results5 select 'Helper call_close not callable', refused('select call_close(1, ''ended'')');

select set_config('request.jwt.claim.sub', :'B', false);
insert into results5 select 'Unread counted', (contact_poll()->>'unread')::int = 1 and contact_poll()->'last'->>'name' = 'Ta One';
insert into results5 select 'Inbox shows it', dm_inbox()->0->>'body' = 'salaam' and (dm_inbox()->0->>'unread')::int = 1;
insert into results5 select 'Thread has the message', dm_thread(:'A')->'messages'->0->>'body' = 'salaam';
insert into results5 select 'Opening marks as read', (contact_poll()->>'unread')::int = 0;
select set_config('t.msg', dm_thread(:'A')->'messages'->0->>'id', false);
select dm_delete(current_setting('t.msg')::bigint);
insert into results5 select 'Cannot delete the other person''s message', json_array_length(dm_thread(:'A')->'messages') = 1;
select dm_report(current_setting('t.msg')::bigint, 'Harassment');
insert into results5 select 'Member cannot read reports', refused('select admin_message_reports()');
select set_config('request.jwt.claim.sub', :'C', false);
insert into results5 select 'Third person sees nothing', json_array_length(dm_inbox()) = 0 and json_array_length(dm_thread(:'A')->'messages') = 0;
insert into results5 select 'Third person cannot report it', refused(format('select dm_report(%s, ''x'')', current_setting('t.msg')));

-- call: ring, answer, candidates, end
select set_config('request.jwt.claim.sub', :'A', false);
insert into results5 select 'Sender sees read', (dm_thread(:'B')->'messages'->0->>'read')::boolean;
select set_config('t.call', call_start(:'B', true, 'OFFER')->>'id', false);
select call_ice_add(current_setting('t.call')::bigint, 'a-cand');
select set_config('request.jwt.claim.sub', :'C', false);
insert into results5 select 'Outsider cannot poll a call', refused(format('select call_poll(%s)', current_setting('t.call')));
insert into results5 select 'Outsider cannot answer', not call_answer(current_setting('t.call')::bigint, 'x');
select call_end(current_setting('t.call')::bigint);
select set_config('request.jwt.claim.sub', :'B', false);
insert into results5 select 'Callee is told', (contact_poll()->'call'->>'id') = current_setting('t.call') and (contact_poll()->'call'->>'video')::boolean;
insert into results5 select 'Callee gets offer and candidate', call_poll(current_setting('t.call')::bigint)->>'offer' = 'OFFER' and call_poll(current_setting('t.call')::bigint)->'ice'->0->>'c' = 'a-cand';
insert into results5 select 'Callee answers', call_answer(current_setting('t.call')::bigint, 'ANSWER');
insert into results5 select 'Cannot answer twice', not call_answer(current_setting('t.call')::bigint, 'AGAIN');
select set_config('request.jwt.claim.sub', :'A', false);
insert into results5 select 'Caller gets the answer', call_poll(current_setting('t.call')::bigint)->>'answer' = 'ANSWER' and json_array_length(call_poll(current_setting('t.call')::bigint)->'ice') = 0;
reset role; update calls set answered_at = now() - interval '65 seconds' where id = current_setting('t.call')::bigint; set role authenticated;
select call_end(current_setting('t.call')::bigint); select call_end(current_setting('t.call')::bigint);
insert into results5 select 'Call line in chat, once', (select count(*) from json_array_elements(dm_thread(:'B')->'messages') m where m->>'body' = 'video:ended:65') = 1;
reset role;
insert into results5 select 'Connection details deleted', (select offer is null and answer is null from calls where id = current_setting('t.call')::bigint) and not exists (select 1 from call_ice);
set role authenticated;

-- missed, declined, busy
select set_config('t.call', call_start(:'B', false, 'O2')->>'id', false);
reset role; update calls set created_at = now() - interval '50 seconds' where id = current_setting('t.call')::bigint; set role authenticated;
insert into results5 select 'Unanswered call becomes missed', call_poll(current_setting('t.call')::bigint)->>'status' = 'missed';
select set_config('request.jwt.claim.sub', :'B', false);
insert into results5 select 'Missed call is unread for callee', (contact_poll()->>'unread')::int = 1 and contact_poll()->>'call' is null;
select set_config('request.jwt.claim.sub', :'A', false);
select set_config('t.call', call_start(:'B', false, 'O3')->>'id', false);
select set_config('request.jwt.claim.sub', :'B', false);
insert into follows (followee) values (:'C');
select call_end(current_setting('t.call')::bigint);
select set_config('request.jwt.claim.sub', :'A', false);
insert into results5 select 'Declined reaches the caller', call_poll(current_setting('t.call')::bigint)->>'status' = 'declined';
select call_start(:'B', false, 'O4');
select set_config('request.jwt.claim.sub', :'C', false);
insert into follows (followee) values (:'B');
insert into results5 select 'Busy when already ringing', call_start(:'B', false, 'O5')->>'status' = 'busy';

-- block ends contact
select set_config('request.jwt.claim.sub', :'B', false);
insert into blocks (blocked) values (:'A');
insert into results5 select 'Blocked person hidden in inbox', dm_inbox()::text not like '%ta_one%';
select set_config('request.jwt.claim.sub', :'A', false);
insert into results5 select 'Blocked cannot message', refused(format('select dm_send(%L, %L)', :'B', 'hi'));
insert into results5 select 'Blocked cannot call', refused(format('select call_start(%L, true, %L)', :'B', 'sdp'));
insert into results5 select 'Thread says no contact', not (dm_thread(:'B')->>'can_contact')::boolean;

-- one phone, one account
select push_register('token-aaaaaaaaaaaaaaaaaaaaaa');
select set_config('request.jwt.claim.sub', :'C', false);
select push_register('token-aaaaaaaaaaaaaaaaaaaaaa');
reset role;
insert into results5 select 'Phone moves to the new account', (select user_id = :'C' from push_tokens where token = 'token-aaaaaaaaaaaaaaaaaaaaaa');
set role anon;
select set_config('request.jwt.claim.sub', '', false);
reset role;
insert into results5 select 'Visitors cannot call the functions', not has_function_privilege('anon', 'public.dm_send(uuid, text)', 'execute') and not has_function_privilege('anon', 'public.contact_poll()', 'execute');
select (case when ok then 'PASS ' else 'FAIL ' end) || name from results5;
select 'TOTAL ' || count(*) || ', FAILED ' || count(*) filter (where ok is not true) from results5;
