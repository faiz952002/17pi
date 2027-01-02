-- 17π Community — database schema for Supabase (Postgres). Run once in: Supabase → SQL Editor → New query → Run.
-- Safe by default: Row Level Security on every table; only signed-in users can read; users change only their own rows.
-- Re-running is safe (IF NOT EXISTS / OR REPLACE everywhere).

-- ───────────── Profiles ─────────────
create table if not exists public.profiles (
  id uuid primary key references auth.users (id) on delete cascade,
  username text not null unique check (username ~ '^[a-z0-9_]{3,20}$'),
  display_name text not null check (char_length(display_name) between 1 and 40),
  bio text not null default '' check (char_length(bio) <= 160),
  avatar_path text,
  is_admin boolean not null default false,
  adult_confirmed boolean not null check (adult_confirmed),  -- community is 18+; must be confirmed to join
  rules_accepted_at timestamptz not null default now(),
  created_at timestamptz not null default now()
);

-- ───────────── Posts ─────────────
create table if not exists public.posts (
  id bigint generated always as identity primary key,
  author uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  body text not null default '' check (char_length(body) <= 2000),
  topic text not null default 'general'
    check (topic in ('general', 'islamic_wisdom', 'self_growth', 'learn_skills', 'peace_inside')),
  media_path text,
  media_type text check (media_type in ('image', 'video')),
  ai_checked boolean not null default false,       -- the app ran the on-device AI check before upload
  hidden boolean not null default false,           -- hidden by reports or an admin
  created_at timestamptz not null default now(),
  check (char_length(body) > 0 or media_path is not null),
  check ((media_path is null) = (media_type is null)),
  check (media_path is null or ai_checked)
);
create index if not exists posts_created_idx on public.posts (created_at desc);
create index if not exists posts_author_idx on public.posts (author);

create table if not exists public.likes (
  post_id bigint not null references public.posts (id) on delete cascade,
  user_id uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (post_id, user_id)
);

create table if not exists public.comments (
  id bigint generated always as identity primary key,
  post_id bigint not null references public.posts (id) on delete cascade,
  author uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  body text not null check (char_length(body) between 1 and 500),
  hidden boolean not null default false,
  created_at timestamptz not null default now()
);
create index if not exists comments_post_idx on public.comments (post_id, created_at);

create table if not exists public.saves (
  post_id bigint not null references public.posts (id) on delete cascade,
  user_id uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (post_id, user_id)
);

create table if not exists public.blocks (
  blocker uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  blocked uuid not null references public.profiles (id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (blocker, blocked),
  check (blocker <> blocked)
);

create table if not exists public.reports (
  id bigint generated always as identity primary key,
  post_id bigint references public.posts (id) on delete cascade,
  comment_id bigint references public.comments (id) on delete cascade,
  reporter uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  reason text not null check (reason in ('adult', 'violence', 'hate', 'harassment', 'spam', 'false_info', 'child_safety', 'other')),
  details text not null default '' check (char_length(details) <= 500),
  created_at timestamptz not null default now(),
  check ((post_id is null) <> (comment_id is null))
);
create unique index if not exists reports_once_post on public.reports (post_id, reporter) where post_id is not null;
create unique index if not exists reports_once_comment on public.reports (comment_id, reporter) where comment_id is not null;

-- ───────────── Helpers ─────────────
create or replace function public.is_admin() returns boolean
language sql stable security definer set search_path = public as $$
  select coalesce((select is_admin from public.profiles where id = auth.uid()), false)
$$;

-- Hide content automatically once 3 different people report it (admins can review and restore or delete).
-- A single child-safety report hides it at once.
create or replace function public.auto_hide_reported() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  if new.post_id is not null then
    if new.reason = 'child_safety' or (select count(distinct reporter) from public.reports where post_id = new.post_id) >= 3 then
      update public.posts set hidden = true where id = new.post_id;
    end if;
  else
    if new.reason = 'child_safety' or (select count(distinct reporter) from public.reports where comment_id = new.comment_id) >= 3 then
      update public.comments set hidden = true where id = new.comment_id;
    end if;
  end if;
  return new;
end $$;
drop trigger if exists reports_auto_hide on public.reports;
create trigger reports_auto_hide after insert on public.reports for each row execute function public.auto_hide_reported();

-- Simple anti-spam: at most 20 posts and 100 comments per user per hour.
create or replace function public.rate_limit() returns trigger
language plpgsql security definer set search_path = public as $$
declare n int;
begin
  if tg_table_name = 'posts' then
    select count(*) into n from public.posts where author = new.author and created_at > now() - interval '1 hour';
    if n >= 20 then raise exception 'Too many posts. Please try again later.'; end if;
  else
    select count(*) into n from public.comments where author = new.author and created_at > now() - interval '1 hour';
    if n >= 100 then raise exception 'Too many comments. Please try again later.'; end if;
  end if;
  return new;
end $$;
drop trigger if exists posts_rate_limit on public.posts;
create trigger posts_rate_limit before insert on public.posts for each row execute function public.rate_limit();
drop trigger if exists comments_rate_limit on public.comments;
create trigger comments_rate_limit before insert on public.comments for each row execute function public.rate_limit();

-- Admin: hide or restore a post.
create or replace function public.set_post_hidden(p_id bigint, p_hidden boolean) returns void
language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'Not allowed'; end if;
  update public.posts set hidden = p_hidden where id = p_id;
end $$;

-- Delete my account and everything I posted (the app deletes my uploaded files first through Storage).
create or replace function public.delete_my_account() returns void
language plpgsql security definer set search_path = public, auth as $$
begin
  if auth.uid() is null then raise exception 'Not signed in'; end if;
  delete from auth.users where id = auth.uid();   -- cascades to profile, posts, likes, comments, saves, blocks, reports
end $$;

-- Edit my profile (the app has no PATCH; this checks the same rules as the table).
create or replace function public.update_my_profile(p_display_name text, p_bio text, p_avatar_path text) returns void
language plpgsql security invoker set search_path = public as $$
begin
  update public.profiles set display_name = p_display_name, bio = coalesce(p_bio, ''), avatar_path = p_avatar_path
  where id = auth.uid();
end $$;

-- ═════════════ Version 2: social features (stories, follows, reactions, replies, notifications, admin) ═════════════
alter table public.profiles add column if not exists cover_path text;
alter table public.profiles add column if not exists verified boolean not null default false;   -- set only by admins
alter table public.profiles add column if not exists suspended boolean not null default false;  -- set only by admins

alter table public.posts add column if not exists visibility text not null default 'public' check (visibility in ('public', 'followers', 'private'));
alter table public.posts add column if not exists location text check (location is null or char_length(location) <= 80);
alter table public.posts add column if not exists is_reel boolean not null default false;

create table if not exists public.post_media (
  post_id bigint not null references public.posts (id) on delete cascade,
  idx smallint not null check (idx between 0 and 9),
  path text not null,
  type text not null check (type in ('image', 'video')),
  primary key (post_id, idx)
);
insert into public.post_media (post_id, idx, path, type)
select id, 0, media_path, media_type from public.posts where media_path is not null
on conflict do nothing;

create table if not exists public.follows (
  follower uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  followee uuid not null references public.profiles (id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (follower, followee),
  check (follower <> followee)
);
create index if not exists follows_followee_idx on public.follows (followee);

create table if not exists public.reactions (
  post_id bigint not null references public.posts (id) on delete cascade,
  user_id uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  kind text not null check (kind in ('like', 'love', 'haha', 'wow', 'sad')),
  created_at timestamptz not null default now(),
  primary key (post_id, user_id)
);
insert into public.reactions (post_id, user_id, kind, created_at)
select post_id, user_id, 'like', created_at from public.likes on conflict do nothing;

alter table public.comments add column if not exists parent_id bigint references public.comments (id) on delete cascade;
create table if not exists public.comment_likes (
  comment_id bigint not null references public.comments (id) on delete cascade,
  user_id uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  primary key (comment_id, user_id)
);

create table if not exists public.shares (
  id bigint generated always as identity primary key,
  post_id bigint not null references public.posts (id) on delete cascade,
  user_id uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  created_at timestamptz not null default now()
);
create index if not exists shares_post_idx on public.shares (post_id);

create table if not exists public.stories (
  id bigint generated always as identity primary key,
  author uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  media_path text not null,
  media_type text not null check (media_type in ('image', 'video')),
  caption text not null default '' check (char_length(caption) <= 200),
  visibility text not null default 'public' check (visibility in ('public', 'followers')),
  ai_checked boolean not null check (ai_checked),
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default now() + interval '24 hours'
);
create index if not exists stories_author_idx on public.stories (author, created_at desc);

create table if not exists public.story_views (
  story_id bigint not null references public.stories (id) on delete cascade,
  viewer uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  reaction text check (reaction is null or reaction in ('like', 'love', 'haha', 'wow', 'sad')),
  viewed_at timestamptz not null default now(),
  primary key (story_id, viewer)
);

create table if not exists public.story_replies (
  id bigint generated always as identity primary key,
  story_id bigint not null references public.stories (id) on delete cascade,
  author uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  body text not null check (char_length(body) between 1 and 300),
  created_at timestamptz not null default now()
);

create table if not exists public.notifications (
  id bigint generated always as identity primary key,
  user_id uuid not null references public.profiles (id) on delete cascade,     -- who receives it
  actor uuid not null references public.profiles (id) on delete cascade,       -- who did it
  kind text not null check (kind in ('follow', 'reaction', 'comment', 'reply', 'mention', 'story_reaction', 'story_reply', 'share')),
  post_id bigint references public.posts (id) on delete cascade,
  comment_id bigint references public.comments (id) on delete cascade,
  story_id bigint references public.stories (id) on delete cascade,
  read boolean not null default false,
  created_at timestamptz not null default now()
);
create index if not exists notifications_user_idx on public.notifications (user_id, created_at desc);

-- Can the current user see this post? (public; followers-only for followers; private for the author)
create or replace function public.can_see_post(p_author uuid, p_visibility text) returns boolean
language sql stable security definer set search_path = public as $$
  select p_author = auth.uid()
      or p_visibility = 'public'
      or (p_visibility = 'followers' and exists (select 1 from public.follows f where f.follower = auth.uid() and f.followee = p_author))
$$;

create or replace function public.is_active_member() returns boolean
language sql stable security definer set search_path = public as $$
  select exists (select 1 from public.profiles where id = auth.uid() and not suspended)
$$;

-- Notifications are written only by these triggers (never directly by users).
create or replace function public.notify(p_user uuid, p_kind text, p_post bigint, p_comment bigint, p_story bigint) returns void
language plpgsql security definer set search_path = public as $$
begin
  if p_user is null or p_user = auth.uid() then return; end if;
  if exists (select 1 from public.blocks where blocker = p_user and blocked = auth.uid()) then return; end if;
  insert into public.notifications (user_id, actor, kind, post_id, comment_id, story_id) values (p_user, auth.uid(), p_kind, p_post, p_comment, p_story);
end $$;

create or replace function public.notify_mentions(p_text text, p_post bigint, p_comment bigint) returns void
language plpgsql security definer set search_path = public as $$
declare u uuid;
begin
  for u in select distinct pr.id from public.profiles pr
           where pr.username in (select lower(m[1]) from regexp_matches(coalesce(p_text, ''), '@([A-Za-z0-9_]{3,20})', 'g') as m)
           limit 10
  loop
    perform public.notify(u, 'mention', p_post, p_comment, null);
  end loop;
end $$;

create or replace function public.on_social_insert() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  if tg_table_name = 'follows' then
    perform public.notify(new.followee, 'follow', null, null, null);
  elsif tg_table_name = 'reactions' then
    perform public.notify((select author from public.posts where id = new.post_id), 'reaction', new.post_id, null, null);
  elsif tg_table_name = 'comments' then
    if new.parent_id is not null then
      perform public.notify((select author from public.comments where id = new.parent_id), 'reply', new.post_id, new.id, null);
    else
      perform public.notify((select author from public.posts where id = new.post_id), 'comment', new.post_id, new.id, null);
    end if;
    perform public.notify_mentions(new.body, new.post_id, new.id);
  elsif tg_table_name = 'posts' then
    perform public.notify_mentions(new.body, new.id, null);
  elsif tg_table_name = 'shares' then
    perform public.notify((select author from public.posts where id = new.post_id), 'share', new.post_id, null, null);
  elsif tg_table_name = 'story_replies' then
    perform public.notify((select author from public.stories where id = new.story_id), 'story_reply', null, null, new.story_id);
  end if;
  return new;
end $$;

create or replace function public.on_story_reaction() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  if new.reaction is not null and (tg_op = 'INSERT' or old.reaction is distinct from new.reaction) then
    perform public.notify((select author from public.stories where id = new.story_id), 'story_reaction', null, null, new.story_id);
  end if;
  return new;
end $$;

drop trigger if exists follows_notify on public.follows;
create trigger follows_notify after insert on public.follows for each row execute function public.on_social_insert();
drop trigger if exists reactions_notify on public.reactions;
create trigger reactions_notify after insert on public.reactions for each row execute function public.on_social_insert();
drop trigger if exists comments_notify on public.comments;
create trigger comments_notify after insert on public.comments for each row execute function public.on_social_insert();
drop trigger if exists posts_notify on public.posts;
create trigger posts_notify after insert on public.posts for each row execute function public.on_social_insert();
drop trigger if exists shares_notify on public.shares;
create trigger shares_notify after insert on public.shares for each row execute function public.on_social_insert();
drop trigger if exists story_replies_notify on public.story_replies;
create trigger story_replies_notify after insert on public.story_replies for each row execute function public.on_social_insert();
drop trigger if exists story_views_notify on public.story_views;
create trigger story_views_notify after insert or update on public.story_views for each row execute function public.on_story_reaction();

-- Stories: at most 30 per user per day.
create or replace function public.story_rate_limit() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  if (select count(*) from public.stories where author = new.author and created_at > now() - interval '24 hours') >= 30 then
    raise exception 'Too many stories today. Please try again later.';
  end if;
  return new;
end $$;
drop trigger if exists stories_rate_limit on public.stories;
create trigger stories_rate_limit before insert on public.stories for each row execute function public.story_rate_limit();

-- Set or change my reaction on a post (one per person).
create or replace function public.react(p_post bigint, p_kind text) returns void
language plpgsql security invoker set search_path = public as $$
begin
  if p_kind is null then
    delete from public.reactions where post_id = p_post and user_id = auth.uid();
  else
    delete from public.reactions where post_id = p_post and user_id = auth.uid() and kind <> p_kind;
    insert into public.reactions (post_id, kind) values (p_post, p_kind) on conflict do nothing;
  end if;
end $$;

-- React to a story I can see (records the view too).
create or replace function public.view_story(p_story bigint, p_reaction text) returns void
language plpgsql security invoker set search_path = public as $$
begin
  insert into public.story_views (story_id, reaction) values (p_story, p_reaction)
  on conflict (story_id, viewer) do update set reaction = coalesce(excluded.reaction, public.story_views.reaction);
end $$;

-- Edit my profile (v2: with cover photo).
create or replace function public.update_my_profile_v2(p_display_name text, p_bio text, p_avatar_path text, p_cover_path text) returns void
language plpgsql security invoker set search_path = public as $$
begin
  update public.profiles set display_name = p_display_name, bio = coalesce(p_bio, ''), avatar_path = p_avatar_path, cover_path = p_cover_path
  where id = auth.uid();
end $$;

create or replace function public.mark_notifications_read() returns void
language sql security invoker set search_path = public as $$
  update public.notifications set read = true where user_id = auth.uid() and not read
$$;

-- Admin tools.
create or replace function public.admin_set_user(p_user uuid, p_suspended boolean, p_verified boolean) returns void
language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'Not allowed'; end if;
  if p_user = auth.uid() and p_suspended then raise exception 'You cannot suspend yourself'; end if;
  update public.profiles set suspended = coalesce(p_suspended, suspended), verified = coalesce(p_verified, verified) where id = p_user;
end $$;

create or replace function public.admin_stats() returns json
language plpgsql stable security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'Not allowed'; end if;
  return json_build_object(
    'members', (select count(*) from public.profiles),
    'suspended', (select count(*) from public.profiles where suspended),
    'posts', (select count(*) from public.posts),
    'posts_7d', (select count(*) from public.posts where created_at > now() - interval '7 days'),
    'hidden_posts', (select count(*) from public.posts where hidden),
    'comments_7d', (select count(*) from public.comments where created_at > now() - interval '7 days'),
    'stories_live', (select count(*) from public.stories where expires_at > now()),
    'open_reports', (select count(*) from public.reports r where r.created_at > now() - interval '30 days')
  );
end $$;

create or replace view public.admin_reports with (security_invoker = true) as
select r.id, r.post_id, r.comment_id, r.reason, r.details, r.created_at,
       rep.username as reporter_username,
       coalesce(p.author, c.author) as target_user,
       tu.username as target_username,
       coalesce(p.body, c.body) as target_text,
       coalesce(p.hidden, c.hidden) as target_hidden
from public.reports r
join public.profiles rep on rep.id = r.reporter
left join public.posts p on p.id = r.post_id
left join public.comments c on c.id = r.comment_id
left join public.profiles tu on tu.id = coalesce(p.author, c.author)
where public.is_admin();

-- ───────────── Views (all respect the caller's Row Level Security) ─────────────
drop view if exists public.feed;
drop view if exists public.comment_list;
drop view if exists public.profile_cards;
drop view if exists public.story_feed;

create view public.feed with (security_invoker = true) as
select p.id, p.author, p.body, p.topic, p.visibility, p.location, p.is_reel, p.hidden, p.created_at,
       pr.username, pr.display_name, pr.avatar_path, pr.verified,
       coalesce((select json_agg(json_build_object('path', m.path, 'type', m.type) order by m.idx) from public.post_media m where m.post_id = p.id), '[]'::json) as media,
       (select count(*) from public.reactions r where r.post_id = p.id) as reaction_count,
       (select coalesce(json_agg(k.kind order by k.n desc), '[]'::json) from (select kind, count(*) n from public.reactions r where r.post_id = p.id group by kind order by n desc limit 3) k) as top_reactions,
       (select kind from public.reactions r where r.post_id = p.id and r.user_id = auth.uid()) as my_reaction,
       (select count(*) from public.comments c where c.post_id = p.id and not c.hidden) as comment_count,
       (select count(*) from public.shares s where s.post_id = p.id) as share_count,
       exists (select 1 from public.saves s where s.post_id = p.id and s.user_id = auth.uid()) as saved_by_me,
       exists (select 1 from public.follows f where f.follower = auth.uid() and f.followee = p.author) as following_author,
       (select count(*) from public.reactions r where r.post_id = p.id and r.created_at > now() - interval '3 days')
         + 2 * (select count(*) from public.comments c where c.post_id = p.id and c.created_at > now() - interval '3 days')
         + 3 * (select count(*) from public.shares s where s.post_id = p.id and s.created_at > now() - interval '3 days') as trend_score
from public.posts p
join public.profiles pr on pr.id = p.author
where not exists (select 1 from public.blocks b where b.blocker = auth.uid() and b.blocked = p.author)
  and not pr.suspended;

create view public.comment_list with (security_invoker = true) as
select c.id, c.post_id, c.parent_id, c.author, c.body, c.created_at, pr.username, pr.display_name, pr.avatar_path, pr.verified,
       (select count(*) from public.comment_likes l where l.comment_id = c.id) as like_count,
       exists (select 1 from public.comment_likes l where l.comment_id = c.id and l.user_id = auth.uid()) as liked_by_me
from public.comments c join public.profiles pr on pr.id = c.author
where not exists (select 1 from public.blocks b where b.blocker = auth.uid() and b.blocked = c.author);

create view public.profile_cards with (security_invoker = true) as
select pr.id, pr.username, pr.display_name, pr.bio, pr.avatar_path, pr.cover_path, pr.verified, pr.suspended, pr.is_admin, pr.created_at,
       (select count(*) from public.follows f where f.followee = pr.id) as followers,
       (select count(*) from public.follows f where f.follower = pr.id) as following,
       (select count(*) from public.posts p where p.author = pr.id and not p.hidden) as post_count,
       exists (select 1 from public.follows f where f.follower = auth.uid() and f.followee = pr.id) as followed_by_me
from public.profiles pr;

create view public.story_feed with (security_invoker = true) as
select s.id, s.author, s.media_path, s.media_type, s.caption, s.visibility, s.created_at, s.expires_at,
       pr.username, pr.display_name, pr.avatar_path,
       exists (select 1 from public.story_views v where v.story_id = s.id and v.viewer = auth.uid()) as viewed_by_me,
       case when s.author = auth.uid() then (select count(*) from public.story_views v where v.story_id = s.id) end as view_count
from public.stories s join public.profiles pr on pr.id = s.author
where s.expires_at > now() and not pr.suspended
  and not exists (select 1 from public.blocks b where b.blocker = auth.uid() and b.blocked = s.author);

-- ───────────── Row Level Security ─────────────
alter table public.profiles enable row level security;
alter table public.posts enable row level security;
alter table public.likes enable row level security;
alter table public.comments enable row level security;
alter table public.saves enable row level security;
alter table public.blocks enable row level security;
alter table public.reports enable row level security;

drop policy if exists profiles_read on public.profiles;
create policy profiles_read on public.profiles for select to authenticated using (true);
drop policy if exists profiles_insert on public.profiles;
create policy profiles_insert on public.profiles for insert to authenticated with check (id = auth.uid() and not is_admin);
drop policy if exists profiles_update on public.profiles;
create policy profiles_update on public.profiles for update to authenticated using (id = auth.uid()) with check (id = auth.uid());

drop policy if exists posts_read on public.posts;
create policy posts_read on public.posts for select to authenticated using ((not hidden and public.can_see_post(author, visibility)) or author = auth.uid() or public.is_admin());
drop policy if exists posts_insert on public.posts;
create policy posts_insert on public.posts for insert to authenticated with check (author = auth.uid() and not hidden and public.is_active_member());
drop policy if exists posts_delete on public.posts;
create policy posts_delete on public.posts for delete to authenticated using (author = auth.uid() or public.is_admin());

drop policy if exists likes_read on public.likes;
create policy likes_read on public.likes for select to authenticated using (true);
drop policy if exists likes_insert on public.likes;
create policy likes_insert on public.likes for insert to authenticated with check (user_id = auth.uid());
drop policy if exists likes_delete on public.likes;
create policy likes_delete on public.likes for delete to authenticated using (user_id = auth.uid());

drop policy if exists comments_read on public.comments;
create policy comments_read on public.comments for select to authenticated using (not hidden or author = auth.uid() or public.is_admin());
drop policy if exists comments_insert on public.comments;
create policy comments_insert on public.comments for insert to authenticated with check (author = auth.uid() and not hidden and public.is_active_member()
  and exists (select 1 from public.posts p where p.id = post_id));
drop policy if exists comments_delete on public.comments;
create policy comments_delete on public.comments for delete to authenticated using (author = auth.uid() or public.is_admin());

drop policy if exists saves_own on public.saves;
create policy saves_own on public.saves for all to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());
drop policy if exists blocks_own on public.blocks;
create policy blocks_own on public.blocks for all to authenticated using (blocker = auth.uid()) with check (blocker = auth.uid());

drop policy if exists reports_insert on public.reports;
create policy reports_insert on public.reports for insert to authenticated with check (reporter = auth.uid());
drop policy if exists reports_admin_read on public.reports;
create policy reports_admin_read on public.reports for select to authenticated using (public.is_admin());

-- v2 tables
alter table public.post_media enable row level security;
alter table public.follows enable row level security;
alter table public.reactions enable row level security;
alter table public.comment_likes enable row level security;
alter table public.shares enable row level security;
alter table public.stories enable row level security;
alter table public.story_views enable row level security;
alter table public.story_replies enable row level security;
alter table public.notifications enable row level security;

drop policy if exists post_media_read on public.post_media;
create policy post_media_read on public.post_media for select to authenticated using (exists (select 1 from public.posts p where p.id = post_id));
drop policy if exists post_media_insert on public.post_media;
create policy post_media_insert on public.post_media for insert to authenticated
  with check (exists (select 1 from public.posts p where p.id = post_id and p.author = auth.uid()) and split_part(path, '/', 1) = auth.uid()::text);

drop policy if exists follows_read on public.follows;
create policy follows_read on public.follows for select to authenticated using (true);
drop policy if exists follows_insert on public.follows;
create policy follows_insert on public.follows for insert to authenticated with check (follower = auth.uid() and public.is_active_member());
drop policy if exists follows_delete on public.follows;
create policy follows_delete on public.follows for delete to authenticated using (follower = auth.uid());

drop policy if exists reactions_read on public.reactions;
create policy reactions_read on public.reactions for select to authenticated using (true);
drop policy if exists reactions_insert on public.reactions;
create policy reactions_insert on public.reactions for insert to authenticated
  with check (user_id = auth.uid() and public.is_active_member() and exists (select 1 from public.posts p where p.id = post_id));
drop policy if exists reactions_delete on public.reactions;
create policy reactions_delete on public.reactions for delete to authenticated using (user_id = auth.uid());

drop policy if exists comment_likes_read on public.comment_likes;
create policy comment_likes_read on public.comment_likes for select to authenticated using (true);
drop policy if exists comment_likes_insert on public.comment_likes;
create policy comment_likes_insert on public.comment_likes for insert to authenticated with check (user_id = auth.uid() and public.is_active_member());
drop policy if exists comment_likes_delete on public.comment_likes;
create policy comment_likes_delete on public.comment_likes for delete to authenticated using (user_id = auth.uid());

drop policy if exists shares_read on public.shares;
create policy shares_read on public.shares for select to authenticated using (true);
drop policy if exists shares_insert on public.shares;
create policy shares_insert on public.shares for insert to authenticated
  with check (user_id = auth.uid() and public.is_active_member() and exists (select 1 from public.posts p where p.id = post_id));

drop policy if exists stories_read on public.stories;
create policy stories_read on public.stories for select to authenticated using (
  author = auth.uid() or public.is_admin()
  or (expires_at > now() and (visibility = 'public' or exists (select 1 from public.follows f where f.follower = auth.uid() and f.followee = author))));
drop policy if exists stories_insert on public.stories;
create policy stories_insert on public.stories for insert to authenticated
  with check (author = auth.uid() and public.is_active_member() and split_part(media_path, '/', 1) = auth.uid()::text and expires_at <= now() + interval '24 hours 1 minute');
drop policy if exists stories_delete on public.stories;
create policy stories_delete on public.stories for delete to authenticated using (author = auth.uid() or public.is_admin());

drop policy if exists story_views_read on public.story_views;
create policy story_views_read on public.story_views for select to authenticated
  using (viewer = auth.uid() or exists (select 1 from public.stories s where s.id = story_id and s.author = auth.uid()));
drop policy if exists story_views_insert on public.story_views;
create policy story_views_insert on public.story_views for insert to authenticated
  with check (viewer = auth.uid() and exists (select 1 from public.stories s where s.id = story_id));
drop policy if exists story_views_update on public.story_views;
create policy story_views_update on public.story_views for update to authenticated using (viewer = auth.uid()) with check (viewer = auth.uid());

drop policy if exists story_replies_read on public.story_replies;
create policy story_replies_read on public.story_replies for select to authenticated
  using (author = auth.uid() or exists (select 1 from public.stories s where s.id = story_id and s.author = auth.uid()));
drop policy if exists story_replies_insert on public.story_replies;
create policy story_replies_insert on public.story_replies for insert to authenticated
  with check (author = auth.uid() and public.is_active_member() and exists (select 1 from public.stories s where s.id = story_id));

drop policy if exists notifications_own_read on public.notifications;
create policy notifications_own_read on public.notifications for select to authenticated using (user_id = auth.uid());
drop policy if exists notifications_own_update on public.notifications;
create policy notifications_own_update on public.notifications for update to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());
drop policy if exists notifications_own_delete on public.notifications;
create policy notifications_own_delete on public.notifications for delete to authenticated using (user_id = auth.uid());

-- ───────────── Grants: nothing for anonymous visitors; columns users may change are limited ─────────────
revoke all on public.profiles, public.posts, public.likes, public.comments, public.saves, public.blocks, public.reports from anon;
revoke all on public.post_media, public.follows, public.reactions, public.comment_likes, public.shares, public.stories, public.story_views, public.story_replies, public.notifications from anon;
revoke all on public.feed, public.comment_list, public.profile_cards, public.story_feed, public.admin_reports from anon;
grant select, insert on public.profiles to authenticated;
revoke update on public.profiles from authenticated;
grant update (display_name, bio, avatar_path, cover_path) on public.profiles to authenticated;   -- never is_admin, verified, suspended
grant select, insert, delete on public.posts, public.likes, public.comments to authenticated;
grant select, insert, delete on public.saves, public.blocks to authenticated;
grant insert, select on public.reports to authenticated;
grant select on public.feed, public.comment_list, public.profile_cards, public.story_feed, public.admin_reports to authenticated;
grant select, insert on public.post_media to authenticated;
grant select, insert, delete on public.follows, public.reactions, public.comment_likes to authenticated;
grant select, insert on public.shares, public.story_replies to authenticated;
grant select, insert, delete on public.stories to authenticated;
grant select, insert, update on public.story_views to authenticated;
grant select, delete on public.notifications to authenticated;
grant update (read) on public.notifications to authenticated;
revoke execute on function public.notify(uuid, text, bigint, bigint, bigint), public.notify_mentions(text, bigint, bigint) from anon, authenticated, public;
revoke execute on function public.admin_set_user(uuid, boolean, boolean), public.admin_stats() from anon, public;
grant execute on function public.react(bigint, text), public.view_story(bigint, text), public.update_my_profile_v2(text, text, text, text),
  public.mark_notifications_read(), public.admin_set_user(uuid, boolean, boolean), public.admin_stats(), public.can_see_post(uuid, text), public.is_active_member() to authenticated;
revoke execute on function public.delete_my_account(), public.set_post_hidden(bigint, boolean) from anon, public;
grant execute on function public.delete_my_account(), public.set_post_hidden(bigint, boolean), public.is_admin(), public.update_my_profile(text, text, text) to authenticated;
revoke execute on function public.update_my_profile(text, text, text) from anon, public;

-- ───────────── Storage: photos and short videos (public URLs; only the owner can upload to their folder) ─────────────
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('media', 'media', true, 15728640, array['image/jpeg', 'image/png', 'image/webp', 'video/mp4'])
on conflict (id) do update set public = true, file_size_limit = 15728640,
  allowed_mime_types = array['image/jpeg', 'image/png', 'image/webp', 'video/mp4'];

drop policy if exists media_upload_own on storage.objects;
create policy media_upload_own on storage.objects for insert to authenticated
  with check (bucket_id = 'media' and (storage.foldername(name))[1] = auth.uid()::text);
drop policy if exists media_delete_own on storage.objects;
create policy media_delete_own on storage.objects for delete to authenticated
  using (bucket_id = 'media' and ((storage.foldername(name))[1] = auth.uid()::text or public.is_admin()));

-- ───────────── Accountability buddy (Dec 2026) ─────────────
-- A person ("owner") asks a community member to be their buddy; only after the buddy accepts do alerts reach them.
-- Alerts carry only a fixed code (and a count): never which website, app or picture was involved.
create table if not exists public.buddies (
  owner uuid not null references public.profiles (id) on delete cascade,
  buddy uuid not null references public.profiles (id) on delete cascade,
  status text not null default 'pending' check (status in ('pending', 'accepted')),
  created_at timestamptz not null default now(),
  primary key (owner, buddy),
  check (owner <> buddy)
);
alter table public.buddies enable row level security;
drop policy if exists buddies_see on public.buddies;
create policy buddies_see on public.buddies for select to authenticated using (owner = auth.uid() or buddy = auth.uid());
drop policy if exists buddies_end on public.buddies;
create policy buddies_end on public.buddies for delete to authenticated using (owner = auth.uid() or buddy = auth.uid());
grant select, delete on public.buddies to authenticated;

alter table public.notifications add column if not exists detail text;
alter table public.notifications add column if not exists amount int;
alter table public.notifications drop constraint if exists notifications_kind_check;
alter table public.notifications add constraint notifications_kind_check check (kind in (
  'follow', 'reaction', 'comment', 'reply', 'mention', 'story_reaction', 'story_reply', 'share',
  'buddy_request', 'buddy_accept', 'buddy_alert'));

create or replace function public.buddy_request(p_buddy uuid) returns void
language plpgsql security definer set search_path = public as $$
begin
  if not public.is_active_member() then raise exception 'not allowed'; end if;
  if p_buddy = auth.uid() then raise exception 'cannot be your own buddy'; end if;
  if (select count(*) from public.buddies where owner = auth.uid()) >= 3 then raise exception 'at most 3 buddies'; end if;
  if exists (select 1 from public.blocks where blocker = p_buddy and blocked = auth.uid()) then raise exception 'not allowed'; end if;
  insert into public.buddies (owner, buddy) values (auth.uid(), p_buddy) on conflict do nothing;
  if found then perform public.notify(p_buddy, 'buddy_request', null, null, null); end if;
end $$;

create or replace function public.buddy_accept(p_owner uuid) returns void
language plpgsql security definer set search_path = public as $$
begin
  update public.buddies set status = 'accepted' where owner = p_owner and buddy = auth.uid() and status = 'pending';
  if found then perform public.notify(p_owner, 'buddy_accept', null, null, null); end if;
end $$;

-- Sends an alert to every accepted buddy of the caller. At most 30 alerts an hour.
create or replace function public.buddy_alert(p_code text, p_amount int) returns int
language plpgsql security definer set search_path = public as $$
declare n int;
begin
  if p_code not in ('website_off', 'screen_off', 'blocker_off', 'unlock_requested', 'blocked_tries', 'lock_off') then raise exception 'unknown alert'; end if;
  if (select count(*) from public.notifications where actor = auth.uid() and kind = 'buddy_alert' and created_at > now() - interval '1 hour') >= 30 then return 0; end if;
  insert into public.notifications (user_id, actor, kind, detail, amount)
    select b.buddy, auth.uid(), 'buddy_alert', p_code, greatest(0, least(coalesce(p_amount, 0), 100000))
    from public.buddies b where b.owner = auth.uid() and b.status = 'accepted';
  get diagnostics n = row_count;
  return n;
end $$;

revoke execute on function public.buddy_request(uuid), public.buddy_accept(uuid), public.buddy_alert(text, int) from anon, public;
grant execute on function public.buddy_request(uuid), public.buddy_accept(uuid), public.buddy_alert(text, int) to authenticated;

-- ───────────── Support chat usage (Dec 2026) ─────────────
-- Only a per-day message count; the conversation itself is never stored.
create table if not exists public.support_chat_usage (
  user_id uuid not null references public.profiles (id) on delete cascade,
  day date not null default current_date,
  used int not null default 0,
  primary key (user_id, day)
);
alter table public.support_chat_usage enable row level security;
drop policy if exists support_chat_usage_own on public.support_chat_usage;
create policy support_chat_usage_own on public.support_chat_usage for select to authenticated using (user_id = auth.uid());
grant select on public.support_chat_usage to authenticated;

-- Takes one message from today's allowance (40 a day). False when used up.
create or replace function public.support_chat_take() returns boolean
language plpgsql security definer set search_path = public as $$
declare n int;
begin
  if not public.is_active_member() then raise exception 'not allowed'; end if;
  insert into public.support_chat_usage (user_id, day, used) values (auth.uid(), current_date, 1)
    on conflict (user_id, day) do update set used = support_chat_usage.used + 1
    returning used into n;
  return n <= 40;
end $$;
revoke execute on function public.support_chat_take() from anon, public;
grant execute on function public.support_chat_take() to authenticated;

-- ───────────── Focus rooms (Jan 2027) ─────────────
-- Friends share one timer. Minutes are counted by the server from the room's own start time, never sent by the app,
-- so the leaderboard shows only minutes someone really sat in a room. Tables are reached only through the functions below.
create table if not exists public.focus_rooms (
  id bigint generated always as identity primary key,
  code text not null unique check (code ~ '^[A-Z2-9]{6}$'),
  name text not null check (char_length(name) between 1 and 40),
  host uuid not null references public.profiles (id) on delete cascade,
  minutes int not null check (minutes between 5 and 120),
  started_at timestamptz,
  created_at timestamptz not null default now()
);
create table if not exists public.focus_room_members (
  room_id bigint not null references public.focus_rooms (id) on delete cascade,
  user_id uuid not null references public.profiles (id) on delete cascade,
  joined_at timestamptz not null default now(),
  credited_start timestamptz,   -- the start whose minutes were already counted for this person
  primary key (room_id, user_id)
);
create index if not exists focus_room_members_user_idx on public.focus_room_members (user_id);
create table if not exists public.focus_minutes (
  user_id uuid not null references public.profiles (id) on delete cascade,
  day date not null default current_date,
  minutes int not null default 0 check (minutes between 0 and 1440),
  primary key (user_id, day)
);
alter table public.focus_rooms enable row level security;
alter table public.focus_room_members enable row level security;
alter table public.focus_minutes enable row level security;
revoke all on public.focus_rooms, public.focus_room_members, public.focus_minutes from anon, authenticated;

-- Counts one member's minutes for the room's current run (once per run): time since start, at most the room's length.
create or replace function public.focus_room_credit_user(p_room bigint, p_user uuid) returns int
language plpgsql security definer set search_path = public as $$
declare r public.focus_rooms; m public.focus_room_members; n int;
begin
  select * into r from public.focus_rooms where id = p_room;
  select * into m from public.focus_room_members where room_id = p_room and user_id = p_user for update;
  if r.id is null or m.room_id is null or r.started_at is null then return 0; end if;
  if m.credited_start is not distinct from r.started_at then return 0; end if;
  if m.joined_at > r.started_at then return 0; end if;   -- joined after the start: not this run
  n := least(r.minutes, greatest(0, floor(extract(epoch from (now() - r.started_at)) / 60)::int));
  update public.focus_room_members set credited_start = r.started_at where room_id = p_room and user_id = p_user;
  if n > 0 then
    insert into public.focus_minutes (user_id, day, minutes) values (p_user, current_date, n)
      on conflict (user_id, day) do update set minutes = least(1440, focus_minutes.minutes + excluded.minutes);
  end if;
  return n;
end $$;

create or replace function public.focus_room_create(p_name text, p_minutes int) returns text
language plpgsql security definer set search_path = public as $$
declare c text; i int;
begin
  if not public.is_active_member() then raise exception 'not allowed'; end if;
  if (select count(*) from public.focus_rooms where host = auth.uid() and created_at > now() - interval '1 hour') >= 5 then raise exception 'too many rooms, try later'; end if;
  delete from public.focus_rooms where created_at < now() - interval '1 day';
  for i in 1..10 loop
    c := (select string_agg(substr('ABCDEFGHJKLMNPQRSTUVWXYZ23456789', 1 + floor(random() * 32)::int, 1), '') from generate_series(1, 6));
    exit when not exists (select 1 from public.focus_rooms where code = c);
  end loop;
  insert into public.focus_rooms (code, name, host, minutes) values (c, left(btrim(p_name), 40), auth.uid(), p_minutes) returning id into i;
  insert into public.focus_room_members (room_id, user_id) values (i, auth.uid());
  return c;
end $$;

create or replace function public.focus_room_join(p_code text) returns bigint
language plpgsql security definer set search_path = public as $$
declare r public.focus_rooms;
begin
  if not public.is_active_member() then raise exception 'not allowed'; end if;
  select * into r from public.focus_rooms where code = upper(btrim(p_code)) and created_at > now() - interval '1 day';
  if r.id is null then raise exception 'room not found'; end if;
  if exists (select 1 from public.blocks where (blocker = r.host and blocked = auth.uid()) or (blocker = auth.uid() and blocked = r.host)) then raise exception 'room not found'; end if;
  if not exists (select 1 from public.focus_room_members where room_id = r.id and user_id = auth.uid())
     and (select count(*) from public.focus_room_members where room_id = r.id) >= 20 then raise exception 'room is full'; end if;
  insert into public.focus_room_members (room_id, user_id) values (r.id, auth.uid()) on conflict do nothing;
  return r.id;
end $$;

-- Only the host starts a run. Starting again first counts the last run for everyone in the room.
create or replace function public.focus_room_start(p_room bigint) returns void
language plpgsql security definer set search_path = public as $$
begin
  if not exists (select 1 from public.focus_rooms where id = p_room and host = auth.uid()) then raise exception 'only the host can start'; end if;
  perform public.focus_room_credit_user(p_room, m.user_id) from public.focus_room_members m where m.room_id = p_room;
  update public.focus_rooms set started_at = now() where id = p_room;
end $$;

create or replace function public.focus_room_leave(p_room bigint) returns int
language plpgsql security definer set search_path = public as $$
declare n int;
begin
  n := public.focus_room_credit_user(p_room, auth.uid());
  delete from public.focus_room_members where room_id = p_room and user_id = auth.uid();
  delete from public.focus_rooms r where r.id = p_room and not exists (select 1 from public.focus_room_members where room_id = p_room);
  -- the host left: the earliest member becomes host
  update public.focus_rooms set host = (select user_id from public.focus_room_members where room_id = p_room order by joined_at limit 1)
    where id = p_room and host = auth.uid();
  return n;
end $$;

-- Room, members and the server clock (so every phone shows the same timer). Counts the caller's minutes once a run ends.
create or replace function public.focus_room_state(p_room bigint) returns json
language plpgsql security definer set search_path = public as $$
declare r public.focus_rooms;
begin
  if not exists (select 1 from public.focus_room_members where room_id = p_room and user_id = auth.uid()) then raise exception 'not in this room'; end if;
  select * into r from public.focus_rooms where id = p_room;
  if r.started_at is not null and now() >= r.started_at + make_interval(mins => r.minutes) then perform public.focus_room_credit_user(p_room, auth.uid()); end if;
  return json_build_object(
    'id', r.id, 'code', r.code, 'name', r.name, 'minutes', r.minutes, 'host', r.host,
    'started_at', r.started_at, 'now', now(),
    'members', (select coalesce(json_agg(json_build_object('id', p.id, 'username', p.username, 'display_name', p.display_name) order by m.joined_at), '[]'::json)
                from public.focus_room_members m join public.profiles p on p.id = m.user_id where m.room_id = p_room));
end $$;

create or replace function public.focus_my_rooms() returns json
language sql stable security definer set search_path = public as $$
  select coalesce(json_agg(json_build_object('id', r.id, 'code', r.code, 'name', r.name, 'minutes', r.minutes) order by r.created_at desc), '[]'::json)
  from public.focus_rooms r join public.focus_room_members m on m.room_id = r.id
  where m.user_id = auth.uid() and r.created_at > now() - interval '1 day'
$$;

-- Last 7 days of real room minutes: you and the people you follow.
create or replace function public.focus_leaderboard() returns json
language sql stable security definer set search_path = public as $$
  with people as (
    select auth.uid() as id union select followee from public.follows where follower = auth.uid()
  ), totals as (
    select p.id, coalesce(sum(f.minutes), 0)::int as minutes
    from people p left join public.focus_minutes f on f.user_id = p.id and f.day > current_date - 7
    group by p.id
  )
  select coalesce(json_agg(json_build_object('id', t.id, 'username', pr.username, 'display_name', pr.display_name, 'minutes', t.minutes, 'me', t.id = auth.uid())
                  order by t.minutes desc, pr.username), '[]'::json)
  from (select * from totals order by minutes desc limit 30) t join public.profiles pr on pr.id = t.id and not pr.suspended
$$;

revoke execute on function public.focus_room_credit_user(bigint, uuid), public.focus_room_create(text, int), public.focus_room_join(text),
  public.focus_room_start(bigint), public.focus_room_leave(bigint), public.focus_room_state(bigint), public.focus_my_rooms(), public.focus_leaderboard() from anon, public;
grant execute on function public.focus_room_create(text, int), public.focus_room_join(text),
  public.focus_room_start(bigint), public.focus_room_leave(bigint), public.focus_room_state(bigint), public.focus_my_rooms(), public.focus_leaderboard() to authenticated;

-- ───────────── Messages, voice and video calls (Jan 2027) ─────────────
-- Only two members who follow each other (and have not blocked each other) can message or call.
-- The tables are reached only through the functions below. Call sound and video go phone to phone (WebRTC, encrypted);
-- the server only passes the connection details and deletes them when the call ends.
create table if not exists public.direct_messages (
  id bigint generated always as identity primary key,
  sender uuid not null references public.profiles (id) on delete cascade,
  recipient uuid not null references public.profiles (id) on delete cascade,
  kind text not null default 'text' check (kind in ('text', 'call')),
  body text not null check (char_length(body) between 1 and 2000),   -- kind 'call': voice|video : result : seconds
  created_at timestamptz not null default now(),
  read_at timestamptz,
  check (sender <> recipient)
);
create index if not exists direct_messages_pair_idx on public.direct_messages (least(sender, recipient), greatest(sender, recipient), id desc);
create index if not exists direct_messages_unread_idx on public.direct_messages (recipient) where read_at is null;
create index if not exists direct_messages_sender_idx on public.direct_messages (sender, created_at desc);

create table if not exists public.calls (
  id bigint generated always as identity primary key,
  caller uuid not null references public.profiles (id) on delete cascade,
  callee uuid not null references public.profiles (id) on delete cascade,
  video boolean not null,
  status text not null default 'ringing' check (status in ('ringing', 'accepted', 'declined', 'missed', 'busy', 'ended')),
  offer text check (char_length(offer) <= 60000),
  answer text check (char_length(answer) <= 60000),
  created_at timestamptz not null default now(),
  answered_at timestamptz,
  ended_at timestamptz,
  caller_seen timestamptz not null default now(),
  callee_seen timestamptz,
  check (caller <> callee)
);
create index if not exists calls_caller_idx on public.calls (caller, created_at desc);
create index if not exists calls_callee_idx on public.calls (callee, created_at desc);
create table if not exists public.call_ice (
  id bigint generated always as identity primary key,
  call_id bigint not null references public.calls (id) on delete cascade,
  sender uuid not null references public.profiles (id) on delete cascade,
  candidate text not null check (char_length(candidate) <= 2000)
);
create index if not exists call_ice_call_idx on public.call_ice (call_id, id);
create table if not exists public.push_tokens (
  token text primary key check (char_length(token) between 20 and 4096),
  user_id uuid not null references public.profiles (id) on delete cascade,
  updated_at timestamptz not null default now()
);
create index if not exists push_tokens_user_idx on public.push_tokens (user_id);
create table if not exists public.message_reports (
  id bigint generated always as identity primary key,
  reporter uuid not null references public.profiles (id) on delete cascade,
  reported uuid not null references public.profiles (id) on delete cascade,
  body text not null,                      -- the reported message, shared with admins by the person who got it
  reason text not null check (char_length(reason) between 1 and 200),
  created_at timestamptz not null default now()
);
alter table public.direct_messages enable row level security;
alter table public.calls enable row level security;
alter table public.call_ice enable row level security;
alter table public.push_tokens enable row level security;
alter table public.message_reports enable row level security;
revoke all on public.direct_messages, public.calls, public.call_ice, public.push_tokens, public.message_reports from anon, authenticated;

create or replace function public.can_contact(p_other uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select public.is_active_member() and p_other <> auth.uid()
     and exists (select 1 from public.profiles where id = p_other and not suspended)
     and exists (select 1 from public.follows where follower = auth.uid() and followee = p_other)
     and exists (select 1 from public.follows where follower = p_other and followee = auth.uid())
     and not exists (select 1 from public.blocks where (blocker = auth.uid() and blocked = p_other) or (blocker = p_other and blocked = auth.uid()))
$$;

create or replace function public.dm_send(p_to uuid, p_body text) returns bigint
language plpgsql security definer set search_path = public as $$
declare n bigint;
begin
  if not public.can_contact(p_to) then raise exception 'You can message each other only when you both follow each other.'; end if;
  if (select count(*) from public.direct_messages where sender = auth.uid() and created_at > now() - interval '1 minute') >= 30 then
    raise exception 'Too many messages. Please wait a minute.'; end if;
  insert into public.direct_messages (sender, recipient, body) values (auth.uid(), p_to, btrim(p_body)) returning id into n;
  return n;
end $$;

-- Newest 50 messages with one person (older than p_before when given). Reading marks their messages as read.
create or replace function public.dm_thread(p_other uuid, p_before bigint default null) returns json
language plpgsql security definer set search_path = public as $$
begin
  if not public.is_active_member() then raise exception 'not allowed'; end if;
  update public.direct_messages set read_at = now() where sender = p_other and recipient = auth.uid() and read_at is null;
  return json_build_object('can_contact', public.can_contact(p_other), 'messages', (
    select coalesce(json_agg(json_build_object('id', m.id, 'mine', m.sender = auth.uid(), 'kind', m.kind, 'body', m.body, 'created_at', m.created_at, 'read', m.read_at is not null) order by m.id), '[]'::json)
    from (select * from public.direct_messages
          where least(sender, recipient) = least(auth.uid(), p_other) and greatest(sender, recipient) = greatest(auth.uid(), p_other)
            and (p_before is null or id < p_before)
          order by id desc limit 50) m));
end $$;

create or replace function public.dm_inbox() returns json
language sql stable security definer set search_path = public as $$
  with mine as (
    select distinct on (case when sender = auth.uid() then recipient else sender end)
      case when sender = auth.uid() then recipient else sender end as other, id, sender, kind, body, created_at
    from public.direct_messages where sender = auth.uid() or recipient = auth.uid()
    order by 1, id desc
  )
  select coalesce(json_agg(json_build_object('other', m.other, 'username', p.username, 'display_name', p.display_name, 'avatar_path', p.avatar_path, 'verified', p.verified,
      'mine', m.sender = auth.uid(), 'kind', m.kind, 'body', left(m.body, 120), 'created_at', m.created_at,
      'unread', (select count(*) from public.direct_messages u where u.sender = m.other and u.recipient = auth.uid() and u.read_at is null)) order by m.id desc), '[]'::json)
  from (select * from mine order by id desc limit 100) m join public.profiles p on p.id = m.other
  where not exists (select 1 from public.blocks where blocker = auth.uid() and blocked = m.other)
$$;

-- Delete my own message for both people.
create or replace function public.dm_delete(p_id bigint) returns void
language sql security definer set search_path = public as $$
  delete from public.direct_messages where id = p_id and sender = auth.uid() and kind = 'text'
$$;

create or replace function public.dm_report(p_id bigint, p_reason text) returns void
language plpgsql security definer set search_path = public as $$
declare m public.direct_messages;
begin
  select * into m from public.direct_messages where id = p_id and recipient = auth.uid() and kind = 'text';
  if m.id is null then raise exception 'message not found'; end if;
  insert into public.message_reports (reporter, reported, body, reason) values (auth.uid(), m.sender, m.body, p_reason);
end $$;

create or replace function public.admin_message_reports() returns json
language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'Not allowed'; end if;
  return (select coalesce(json_agg(json_build_object('id', r.id, 'body', r.body, 'reason', r.reason, 'created_at', r.created_at, 'reported', r.reported, 'reported_username', b.username, 'reporter_username', a.username) order by r.id desc), '[]'::json)
    from (select * from public.message_reports order by id desc limit 100) r join public.profiles a on a.id = r.reporter join public.profiles b on b.id = r.reported);
end $$;

-- Close a call once: clears the connection details and writes one line into the chat.
create or replace function public.call_close(p_call bigint, p_status text) returns void
language plpgsql security definer set search_path = public as $$
declare c public.calls;
begin
  update public.calls set status = p_status, ended_at = now(), offer = null, answer = null
    where id = p_call and status in ('ringing', 'accepted') returning * into c;
  if c.id is null then return; end if;
  delete from public.call_ice where call_id = p_call;
  insert into public.direct_messages (sender, recipient, kind, body, read_at) values (c.caller, c.callee, 'call',
    (case when c.video then 'video' else 'voice' end) || ':' || p_status || ':' || coalesce(floor(extract(epoch from (now() - c.answered_at)))::int, 0),
    case when p_status = 'missed' then null else now() end);
end $$;

-- In a call right now? A ringing call lasts 45 s; an accepted one counts only while that person's app keeps checking in.
create or replace function public.call_is_busy(p_user uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select exists (select 1 from public.calls where (caller = p_user or callee = p_user) and (
    (status = 'ringing' and created_at > now() - interval '45 seconds')
    or (status = 'accepted' and (case when caller = p_user then caller_seen else coalesce(callee_seen, answered_at) end) > now() - interval '30 seconds')))
$$;

create or replace function public.call_start(p_to uuid, p_video boolean, p_offer text) returns json
language plpgsql security definer set search_path = public as $$
declare n bigint; old bigint;
begin
  if not public.can_contact(p_to) then raise exception 'You can call each other only when you both follow each other.'; end if;
  if (select count(*) from public.calls where caller = auth.uid() and created_at > now() - interval '1 hour') >= 30 then raise exception 'Too many calls. Please try again later.'; end if;
  for old in select id from public.calls where caller = auth.uid() and status in ('ringing', 'accepted') loop
    perform public.call_close(old, (select case when status = 'ringing' then 'missed' else 'ended' end from public.calls where id = old));
  end loop;
  if public.call_is_busy(p_to) then return json_build_object('id', null, 'status', 'busy'); end if;
  insert into public.calls (caller, callee, video, offer) values (auth.uid(), p_to, p_video, p_offer) returning id into n;
  return json_build_object('id', n, 'status', 'ringing');
end $$;

create or replace function public.call_answer(p_call bigint, p_answer text) returns boolean
language plpgsql security definer set search_path = public as $$
begin
  update public.calls set status = 'accepted', answer = p_answer, answered_at = now(), callee_seen = now()
    where id = p_call and callee = auth.uid() and status = 'ringing' and created_at > now() - interval '60 seconds';
  return found;
end $$;

create or replace function public.call_ice_add(p_call bigint, p_candidate text) returns void
language plpgsql security definer set search_path = public as $$
begin
  if not exists (select 1 from public.calls where id = p_call and auth.uid() in (caller, callee) and status in ('ringing', 'accepted')) then return; end if;
  if (select count(*) from public.call_ice where call_id = p_call and sender = auth.uid()) >= 200 then return; end if;
  insert into public.call_ice (call_id, sender, candidate) values (p_call, auth.uid(), p_candidate);
end $$;

-- State of my call, the other side's answer and new connection candidates. Also keeps me "checked in".
create or replace function public.call_poll(p_call bigint, p_after bigint default 0) returns json
language plpgsql security definer set search_path = public as $$
declare c public.calls;
begin
  select * into c from public.calls where id = p_call and auth.uid() in (caller, callee);
  if c.id is null then raise exception 'call not found'; end if;
  if c.status = 'ringing' and c.created_at < now() - interval '45 seconds' then
    perform public.call_close(p_call, 'missed'); c.status := 'missed';
  elsif c.status in ('ringing', 'accepted') then
    update public.calls set caller_seen = case when caller = auth.uid() then now() else caller_seen end,
      callee_seen = case when callee = auth.uid() then now() else callee_seen end where id = p_call;
    -- the other app is gone (battery, no network): end it
    if c.status = 'accepted' and (case when c.caller = auth.uid() then coalesce(c.callee_seen, c.answered_at) else c.caller_seen end) < now() - interval '40 seconds' then
      perform public.call_close(p_call, 'ended'); c.status := 'ended';
    end if;
  end if;
  return json_build_object('status', c.status, 'video', c.video,
    'offer', case when c.callee = auth.uid() and c.status = 'ringing' then c.offer end,
    'answer', case when c.caller = auth.uid() and c.status = 'accepted' then c.answer end,
    'ice', (select coalesce(json_agg(json_build_object('id', i.id, 'c', i.candidate) order by i.id), '[]'::json) from public.call_ice i where i.call_id = p_call and i.sender <> auth.uid() and i.id > p_after));
end $$;

create or replace function public.call_end(p_call bigint) returns void
language plpgsql security definer set search_path = public as $$
declare c public.calls;
begin
  select * into c from public.calls where id = p_call and auth.uid() in (caller, callee);
  if c.id is null then return; end if;
  perform public.call_close(p_call, case when c.status = 'accepted' then 'ended' when c.callee = auth.uid() then 'declined' else 'missed' end);
end $$;

-- One small check for the whole app: is someone calling me, and how many messages are unread?
create or replace function public.contact_poll() returns json
language sql stable security definer set search_path = public as $$
  select json_build_object(
    'unread', (select count(*) from public.direct_messages m where m.recipient = auth.uid() and m.read_at is null
                 and not exists (select 1 from public.blocks where blocker = auth.uid() and blocked = m.sender)),
    'last', (select json_build_object('id', m.id, 'other', m.sender, 'name', p.display_name, 'kind', m.kind) from public.direct_messages m join public.profiles p on p.id = m.sender
               where m.recipient = auth.uid() and m.read_at is null and not exists (select 1 from public.blocks where blocker = auth.uid() and blocked = m.sender) order by m.id desc limit 1),
    'call', (select json_build_object('id', c.id, 'video', c.video, 'other', c.caller, 'username', p.username, 'name', p.display_name, 'avatar_path', p.avatar_path)
               from public.calls c join public.profiles p on p.id = c.caller
               where c.callee = auth.uid() and c.status = 'ringing' and c.created_at > now() - interval '45 seconds' order by c.id desc limit 1))
$$;

-- This phone's address for call and message alerts (Firebase). One phone belongs to one account at a time.
create or replace function public.push_register(p_token text) returns void
language plpgsql security definer set search_path = public as $$
begin
  if not public.is_active_member() then raise exception 'not allowed'; end if;
  insert into public.push_tokens (token, user_id) values (p_token, auth.uid())
    on conflict (token) do update set user_id = auth.uid(), updated_at = now();
  delete from public.push_tokens where user_id = auth.uid() and token not in (select token from public.push_tokens where user_id = auth.uid() order by updated_at desc limit 5);
end $$;
create or replace function public.push_forget(p_token text) returns void
language sql security definer set search_path = public as $$ delete from public.push_tokens where token = p_token and user_id = auth.uid() $$;

revoke execute on function public.can_contact(uuid), public.dm_send(uuid, text), public.dm_thread(uuid, bigint), public.dm_inbox(), public.dm_delete(bigint), public.dm_report(bigint, text),
  public.admin_message_reports(), public.call_start(uuid, boolean, text), public.call_answer(bigint, text), public.call_ice_add(bigint, text), public.call_poll(bigint, bigint), public.call_end(bigint),
  public.contact_poll(), public.push_register(text), public.push_forget(text) from anon, public;
revoke execute on function public.call_close(bigint, text), public.call_is_busy(uuid) from anon, authenticated, public;
grant execute on function public.can_contact(uuid), public.dm_send(uuid, text), public.dm_thread(uuid, bigint), public.dm_inbox(), public.dm_delete(bigint), public.dm_report(bigint, text),
  public.admin_message_reports(), public.call_start(uuid, boolean, text), public.call_answer(bigint, text), public.call_ice_add(bigint, text), public.call_poll(bigint, bigint), public.call_end(bigint),
  public.contact_poll(), public.push_register(text), public.push_forget(text) to authenticated;
