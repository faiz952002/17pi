-- Accountability buddy: request, accept, alerts only to accepted buddies, no forging.
\set ON_ERROR_STOP 0
\set QUIET 1
\pset format unaligned
\pset tuples_only on
create table if not exists public.results3 (name text, ok boolean);
grant insert, select on public.results3 to authenticated;
insert into auth.users values ('20000000-0000-0000-0000-000000000001'),('20000000-0000-0000-0000-000000000002'),('20000000-0000-0000-0000-000000000003') on conflict do nothing;
\set A '20000000-0000-0000-0000-000000000001'
\set B '20000000-0000-0000-0000-000000000002'
\set C '20000000-0000-0000-0000-000000000003'
set role authenticated;
select set_config('request.jwt.claim.sub', :'A', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'A', 'amir', 'Amir', true);
select set_config('request.jwt.claim.sub', :'B', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'B', 'bina', 'Bina', true);
select set_config('request.jwt.claim.sub', :'C', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'C', 'chetan', 'Chetan', true);

select set_config('request.jwt.claim.sub', :'A', false);
select buddy_request(:'B');
insert into results3 select 'Request is pending', exists (select 1 from buddies where owner = :'A' and buddy = :'B' and status = 'pending');
insert into results3 select 'No alert before accept', (select buddy_alert('website_off', 0) = 0);
do $$ begin perform buddy_request(auth.uid()); insert into results3 values ('Cannot be own buddy', false); exception when others then insert into results3 values ('Cannot be own buddy', true); end $$;
do $$ begin insert into buddies (owner, buddy, status) values (auth.uid(), '20000000-0000-0000-0000-000000000003', 'accepted'); insert into results3 values ('Cannot write buddies directly', false); exception when others then insert into results3 values ('Cannot write buddies directly', true); end $$;

select set_config('request.jwt.claim.sub', :'B', false);
insert into results3 select 'Buddy got request', exists (select 1 from notifications where kind = 'buddy_request' and actor = :'A');
select set_config('request.jwt.claim.sub', :'C', false);
select buddy_accept(:'A');
insert into results3 select 'Stranger cannot accept', not exists (select 1 from buddies where owner = :'A' and status = 'accepted');
insert into results3 select 'Stranger cannot see the pair', not exists (select 1 from buddies where owner = :'A');

select set_config('request.jwt.claim.sub', :'B', false);
select buddy_accept(:'A');
select set_config('request.jwt.claim.sub', :'A', false);
insert into results3 select 'Owner told of accept', exists (select 1 from notifications where kind = 'buddy_accept' and actor = :'B');
insert into results3 select 'Alert reaches 1 buddy', (select buddy_alert('blocked_tries', 4) = 1);
do $$ begin perform buddy_alert('visited pornsite.com', 1); insert into results3 values ('Free text alerts refused', false); exception when others then insert into results3 values ('Free text alerts refused', true); end $$;
select set_config('request.jwt.claim.sub', :'B', false);
insert into results3 select 'Buddy sees alert code and count', exists (select 1 from notifications where kind = 'buddy_alert' and actor = :'A' and detail = 'blocked_tries' and amount = 4);
select set_config('request.jwt.claim.sub', :'C', false);
insert into results3 select 'Others see no alert', not exists (select 1 from notifications where kind = 'buddy_alert');
select set_config('request.jwt.claim.sub', :'B', false);
delete from buddies where owner = :'A';
select set_config('request.jwt.claim.sub', :'A', false);
insert into results3 select 'After buddy ends it, no alerts', (select buddy_alert('screen_off', 0) = 0);
-- support chat allowance
select set_config('request.jwt.claim.sub', :'C', false);
insert into results3 select 'Chat allowance: first message ok', (select support_chat_take());
do $$ begin for i in 1..39 loop perform support_chat_take(); end loop; end $$;
insert into results3 select 'Chat allowance: 41st refused', not (select support_chat_take());
do $$ begin insert into support_chat_usage (user_id, used) values (auth.uid(), 0); insert into results3 values ('Cannot reset own allowance', false); exception when others then insert into results3 values ('Cannot reset own allowance', true); end $$;
reset role;
select (case when ok then 'PASS ' else 'FAIL ' end) || name from results3;
select 'TOTAL ' || count(*) || ', FAILED ' || count(*) filter (where not ok) from results3;
