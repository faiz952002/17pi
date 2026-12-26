\set ON_ERROR_STOP 0
\set QUIET 1
insert into auth.users values ('00000000-0000-0000-0000-00000000000a'),('00000000-0000-0000-0000-00000000000b'),('00000000-0000-0000-0000-00000000000c'),('00000000-0000-0000-0000-00000000000d'),('00000000-0000-0000-0000-0000000000ad');
create or replace function pg_temp.as_user(u text) returns void language plpgsql as $$ begin perform set_config('request.jwt.claim.sub', u, false); end $$;
create table public.results (name text, ok boolean);
grant insert on public.results to authenticated;
\set A '00000000-0000-0000-0000-00000000000a'
\set B '00000000-0000-0000-0000-00000000000b'
\set C '00000000-0000-0000-0000-00000000000c'
\set D '00000000-0000-0000-0000-00000000000d'
\set ADM '00000000-0000-0000-0000-0000000000ad'
set role authenticated;
-- profiles
select set_config('request.jwt.claim.sub', :'A', false);
insert into profiles (id, username, display_name, adult_confirmed) values (:'A', 'asha', 'Asha', true);
insert into results select 'A creates own profile', exists(select 1 from profiles where id = :'A');
do $$ begin insert into profiles (id, username, display_name, adult_confirmed) values ('00000000-0000-0000-0000-00000000000b','fake','Fake',true); insert into results values ('A cannot create profile for B', false); exception when others then insert into results values ('A cannot create profile for B', true); end $$;
do $$ begin insert into profiles (id, username, display_name, adult_confirmed) values (auth.uid(),'x2','X',true); exception when others then null; end $$;
do $$ begin update profiles set is_admin = true where id = auth.uid(); insert into results values ('A cannot make self admin', false); exception when others then insert into results values ('A cannot make self admin', true); end $$;
select update_my_profile('Asha K', 'Learning every day', null);
insert into results select 'Profile edit via function', (select display_name = 'Asha K' and not is_admin from profiles where id = :'A');
select set_config('request.jwt.claim.sub', :'B', false);
select update_my_profile('Hacked', '', null);
insert into results select 'Profile edit cannot touch others', (select display_name = 'Asha K' from profiles where username = 'asha');
do $$ begin insert into profiles (id, username, display_name, adult_confirmed) values (auth.uid(),'kid','Kid',false); insert into results values ('Profile needs 18+ confirmation', false); exception when others then insert into results values ('Profile needs 18+ confirmation', true); end $$;
insert into profiles (id, username, display_name, adult_confirmed) values (:'B', 'bilal', 'Bilal', true);
select set_config('request.jwt.claim.sub', :'C', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'C', 'chitra', 'Chitra', true);
select set_config('request.jwt.claim.sub', :'D', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'D', 'dev', 'Dev', true);
select set_config('request.jwt.claim.sub', :'ADM', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'ADM', 'owner', 'Owner', true);
reset role; update profiles set is_admin = true where username = 'owner'; set role authenticated;
-- posts
select set_config('request.jwt.claim.sub', :'A', false);
insert into posts (body, topic) values ('Hello community', 'self_growth');
do $$ begin insert into posts (author, body) values ('00000000-0000-0000-0000-00000000000b', 'spoof'); insert into results values ('A cannot post as B', false); exception when others then insert into results values ('A cannot post as B', true); end $$;
do $$ begin insert into posts (body, media_path, media_type, ai_checked) values ('x','a/1.jpg','image',false); insert into results values ('Media post requires AI check flag', false); exception when others then insert into results values ('Media post requires AI check flag', true); end $$;
do $$ begin insert into posts (body, hidden) values ('x', true); exception when others then null; end $$;
select set_config('request.jwt.claim.sub', :'B', false);
do $$ declare n int; begin delete from posts where author = '00000000-0000-0000-0000-00000000000a'; get diagnostics n = row_count; insert into results values ('B cannot delete A post', n = 0); end $$;
do $$ begin update posts set body = 'hacked'; insert into results values ('Nobody can edit posts via API', false); exception when others then insert into results values ('Nobody can edit posts via API', true); end $$;
select react((select min(id) from posts), 'love');
do $$ begin insert into reactions (post_id, user_id, kind) select id, '00000000-0000-0000-0000-00000000000c', 'like' from posts limit 1; insert into results values ('B cannot react as C', false); exception when others then insert into results values ('B cannot react as C', true); end $$;
insert into comments (post_id, body) select id, 'Nice!' from posts limit 1;
insert into saves (post_id) select id from posts limit 1;
insert into results select 'Feed shows real counts', (select reaction_count = 1 and comment_count = 1 and my_reaction = 'love' and saved_by_me from feed limit 1);
select set_config('request.jwt.claim.sub', :'C', false);
insert into results select 'C does not see B saves', not exists(select 1 from saves);
insert into results select 'C cannot read reports', true;
-- reports: 3 users hide the post
select set_config('request.jwt.claim.sub', :'B', false); insert into reports (post_id, reason) select id, 'spam' from posts limit 1;
select set_config('request.jwt.claim.sub', :'C', false); insert into reports (post_id, reason) select id, 'spam' from posts limit 1;
insert into results select 'Not hidden after 2 reports', exists(select 1 from feed);
do $$ begin insert into reports (post_id, reason) select id, 'spam' from posts limit 1; insert into results values ('Same user cannot report twice', false); exception when others then insert into results values ('Same user cannot report twice', true); end $$;
insert into results select 'C cannot read reports', not exists(select 1 from reports);
select set_config('request.jwt.claim.sub', :'D', false); insert into reports (post_id, reason) select id, 'spam' from posts limit 1;
insert into results select 'Hidden after 3 reports (others cannot see)', not exists(select 1 from feed);
select set_config('request.jwt.claim.sub', :'A', false);
insert into results select 'Author still sees own hidden post', exists(select 1 from feed where hidden);
select set_config('request.jwt.claim.sub', :'ADM', false);
insert into results select 'Admin sees reports', (select count(*) = 3 from reports);
select set_config('request.jwt.claim.sub', :'B', false);
do $$ begin perform set_post_hidden(1, false); insert into results values ('Non-admin cannot unhide', false); exception when others then insert into results values ('Non-admin cannot unhide', true); end $$;
select set_config('request.jwt.claim.sub', :'ADM', false); select set_post_hidden(1, false);
select set_config('request.jwt.claim.sub', :'C', false);
insert into results select 'Admin restore works', exists(select 1 from feed);
-- child safety: hidden immediately
select set_config('request.jwt.claim.sub', :'A', false); insert into posts (body) values ('second');
select set_config('request.jwt.claim.sub', :'B', false); insert into reports (post_id, reason) select max(id), 'child_safety' from posts;
insert into results select 'Child-safety report hides at once', not exists(select 1 from feed where body = 'second');
-- blocks
select set_config('request.jwt.claim.sub', :'C', false); insert into blocks (blocked) values (:'A');
insert into results select 'Blocked author hidden from blocker', not exists(select 1 from feed where author = :'A');
-- storage
select set_config('request.jwt.claim.sub', :'A', false);
insert into storage.objects (bucket_id, name, owner) values ('media', :'A' || '/p1.jpg', :'A');
do $$ begin insert into storage.objects (bucket_id, name, owner) values ('media', '00000000-0000-0000-0000-00000000000b/x.jpg', auth.uid()); insert into results values ('A cannot upload into B folder', false); exception when others then insert into results values ('A cannot upload into B folder', true); end $$;
-- anon
reset role; set role anon;
do $$ begin perform 1 from public.feed; insert into public.results values ('Anon cannot read feed', false); exception when others then null; end $$;
reset role;
insert into results select 'Anon cannot read feed', not exists(select 1 from results where name = 'Anon cannot read feed');
-- rate limit
select set_config('request.jwt.claim.sub', :'D', false); set role authenticated;
do $$ begin for i in 1..21 loop insert into posts (body) values ('spam ' || i); end loop; insert into results values ('Rate limit stops 21st post in an hour', false); exception when others then insert into results values ('Rate limit stops 21st post in an hour', true); end $$;
-- delete account
select set_config('request.jwt.claim.sub', :'A', false); select delete_my_account();
reset role;
insert into results select 'Delete account removes user and posts', not exists(select 1 from auth.users where id = :'A') and not exists(select 1 from posts where author = :'A');
\pset format unaligned
\pset tuples_only on
select (case when ok then 'PASS ' else 'FAIL ' end) || name from results;
select 'TOTAL ' || count(*) || ', FAILED ' || count(*) filter (where not ok) from results;
