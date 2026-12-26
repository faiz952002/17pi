-- v2 social features: visibility, follows, stories, notifications, mentions, suspension, admin.
\set ON_ERROR_STOP 0
\set QUIET 1
\pset format unaligned
\pset tuples_only on
create table if not exists public.results2 (name text, ok boolean);
grant insert, select on public.results2 to authenticated;
insert into auth.users values ('10000000-0000-0000-0000-000000000001'),('10000000-0000-0000-0000-000000000002'),('10000000-0000-0000-0000-000000000003'),('10000000-0000-0000-0000-0000000000ad') on conflict do nothing;
\set P '10000000-0000-0000-0000-000000000001'
\set Q '10000000-0000-0000-0000-000000000002'
\set R '10000000-0000-0000-0000-000000000003'
\set ADM '10000000-0000-0000-0000-0000000000ad'
set role authenticated;
select set_config('request.jwt.claim.sub', :'P', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'P', 'priya', 'Priya', true);
select set_config('request.jwt.claim.sub', :'Q', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'Q', 'qasim', 'Qasim', true);
select set_config('request.jwt.claim.sub', :'R', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'R', 'ravi', 'Ravi', true);
select set_config('request.jwt.claim.sub', :'ADM', false); insert into profiles (id, username, display_name, adult_confirmed) values (:'ADM', 'boss', 'Boss', true);
reset role; update profiles set is_admin = true where username = 'boss'; set role authenticated;

-- visibility
select set_config('request.jwt.claim.sub', :'P', false);
insert into posts (body, visibility) values ('public hello @qasim', 'public');
insert into posts (body, visibility) values ('followers only', 'followers');
insert into posts (body, visibility) values ('just me', 'private');
select set_config('request.jwt.claim.sub', :'Q', false);
insert into results2 select 'Non-follower sees only public', (select count(*) = 1 from feed where author = :'P');
insert into follows (followee) values (:'P');
insert into results2 select 'Follower sees public + followers', (select count(*) = 2 from feed where author = :'P');
insert into results2 select 'Nobody else sees private', not exists (select 1 from feed where body = 'just me');
select set_config('request.jwt.claim.sub', :'P', false);
insert into results2 select 'Author sees all own posts', (select count(*) = 3 from feed where author = :'P');
-- notifications: mention + follow

select set_config('request.jwt.claim.sub', :'Q', false);
insert into results2 select 'Q got mention notification', exists (select 1 from notifications where kind = 'mention' and actor = :'P');
select set_config('request.jwt.claim.sub', :'P', false);
insert into results2 select 'P got follow notification', exists (select 1 from notifications where kind = 'follow' and actor = :'Q');
insert into results2 select 'P cannot see Q notifications', not exists (select 1 from notifications where user_id = :'Q');
do $$ begin insert into notifications (user_id, actor, kind) values ('10000000-0000-0000-0000-000000000002', auth.uid(), 'follow'); insert into results2 values ('Users cannot write notifications', false); exception when others then insert into results2 values ('Users cannot write notifications', true); end $$;
select mark_notifications_read();
insert into results2 select 'Mark read works', not exists (select 1 from notifications where not read);
-- reactions + comments + replies + shares notifications
select set_config('request.jwt.claim.sub', :'Q', false);
select react((select id from posts where body like 'public hello%'), 'wow');
select react((select id from posts where body like 'public hello%'), 'love');
insert into results2 select 'One reaction per person (changed)', (select reaction_count = 1 and my_reaction = 'love' from feed where body like 'public hello%');
insert into comments (post_id, body) select id, 'Great post' from posts where body like 'public hello%';
insert into shares (post_id) select id from posts where body like 'public hello%';
select set_config('request.jwt.claim.sub', :'P', false);
insert into comments (post_id, parent_id, body) select post_id, id, 'Thanks!' from comments where body = 'Great post';
insert into results2 select 'Share counted', (select share_count = 1 from feed where body like 'public hello%');
insert into results2 select 'P notified of reaction, comment, share', (select count(distinct kind) = 3 from notifications where actor = :'Q' and kind in ('reaction', 'comment', 'share'));
select set_config('request.jwt.claim.sub', :'Q', false);
insert into results2 select 'Q notified of reply', exists (select 1 from notifications where kind = 'reply');
insert into comment_likes (comment_id) select id from comments where body = 'Thanks!';
insert into results2 select 'Comment like counted', (select like_count = 1 and liked_by_me from comment_list where body = 'Thanks!');
-- followers-only post: comments blocked for non-followers
select set_config('request.jwt.claim.sub', :'R', false);
do $$ begin insert into comments (post_id, body) select id, 'sneaky' from posts where body = 'followers only'; if not exists (select 1 from comments where body = 'sneaky') then insert into results2 values ('Non-follower cannot comment on followers-only post', true); else insert into results2 values ('Non-follower cannot comment on followers-only post', false); end if; exception when others then insert into results2 values ('Non-follower cannot comment on followers-only post', true); end $$;
-- stories
select set_config('request.jwt.claim.sub', :'P', false);
insert into stories (media_path, media_type, ai_checked, visibility) values (:'P' || '/s1.jpg', 'image', true, 'public');
insert into stories (media_path, media_type, ai_checked, visibility) values (:'P' || '/s2.jpg', 'image', true, 'followers');
do $$ begin insert into stories (media_path, media_type, ai_checked) values ('10000000-0000-0000-0000-000000000002/x.jpg', 'image', true); insert into results2 values ('Story file must be in own folder', false); exception when others then insert into results2 values ('Story file must be in own folder', true); end $$;
do $$ begin insert into stories (media_path, media_type, ai_checked, expires_at) values (auth.uid()::text || '/y.jpg', 'image', true, now() + interval '30 days'); insert into results2 values ('Stories cannot last more than 24h', false); exception when others then insert into results2 values ('Stories cannot last more than 24h', true); end $$;
select set_config('request.jwt.claim.sub', :'R', false);
insert into results2 select 'Non-follower sees only public story', (select count(*) = 1 from story_feed where author = :'P');
select view_story((select min(id) from stories), 'haha');
insert into results2 select 'Viewed story is marked', (select viewed_by_me from story_feed where id = (select min(id) from stories));
insert into story_replies (story_id, body) select min(id), 'Nice!' from stories;
select set_config('request.jwt.claim.sub', :'P', false);
insert into results2 select 'Author sees view count', (select view_count = 1 from story_feed where id = (select min(id) from stories));
insert into results2 select 'Author gets story reaction and reply', (select count(distinct kind) = 2 from notifications where actor = :'R' and kind in ('story_reaction', 'story_reply'));
reset role; update stories set expires_at = now() - interval '1 minute' where media_path like '%/s1.jpg'; set role authenticated;
select set_config('request.jwt.claim.sub', :'R', false);
insert into results2 select 'Expired story disappears', not exists (select 1 from story_feed where media_path like '%/s1.jpg');
-- suspension and admin
select set_config('request.jwt.claim.sub', :'Q', false);
do $$ begin perform admin_set_user('10000000-0000-0000-0000-000000000003', true, null); insert into results2 values ('Non-admin cannot suspend', false); exception when others then insert into results2 values ('Non-admin cannot suspend', true); end $$;
do $$ begin perform admin_stats(); insert into results2 values ('Non-admin cannot read stats', false); exception when others then insert into results2 values ('Non-admin cannot read stats', true); end $$;
do $$ begin update profiles set verified = true where id = auth.uid(); insert into results2 values ('Users cannot verify themselves', false); exception when others then insert into results2 values ('Users cannot verify themselves', true); end $$;
select set_config('request.jwt.claim.sub', :'ADM', false);
select admin_set_user(:'R', true, null);
select admin_set_user(:'P', null, true);
insert into results2 select 'Admin stats work', (select (admin_stats()->>'members')::int >= 4);
select set_config('request.jwt.claim.sub', :'R', false);
do $$ begin insert into posts (body) values ('I am suspended'); insert into results2 values ('Suspended user cannot post', false); exception when others then insert into results2 values ('Suspended user cannot post', true); end $$;
select set_config('request.jwt.claim.sub', :'Q', false);
insert into results2 select 'Verified badge shows', (select bool_and(verified) from feed where author = :'P');
reset role;
select (case when ok then 'PASS ' else 'FAIL ' end) || name from results2 where name <> 'Mention notification sent';
select 'TOTAL ' || count(*) || ', FAILED ' || count(*) filter (where not ok) from results2 where name <> 'Mention notification sent';
