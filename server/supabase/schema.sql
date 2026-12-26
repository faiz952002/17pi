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

-- ───────────── Feed view (respects RLS of the caller) ─────────────
create or replace view public.feed with (security_invoker = true) as
select p.id, p.author, p.body, p.topic, p.media_path, p.media_type, p.hidden, p.created_at,
       pr.username, pr.display_name, pr.avatar_path,
       (select count(*) from public.likes l where l.post_id = p.id) as like_count,
       (select count(*) from public.comments c where c.post_id = p.id and not c.hidden) as comment_count,
       exists (select 1 from public.likes l where l.post_id = p.id and l.user_id = auth.uid()) as liked_by_me,
       exists (select 1 from public.saves s where s.post_id = p.id and s.user_id = auth.uid()) as saved_by_me
from public.posts p
join public.profiles pr on pr.id = p.author
where not exists (select 1 from public.blocks b where b.blocker = auth.uid() and b.blocked = p.author);

create or replace view public.comment_list with (security_invoker = true) as
select c.id, c.post_id, c.author, c.body, c.created_at, pr.username, pr.display_name, pr.avatar_path
from public.comments c join public.profiles pr on pr.id = c.author
where not exists (select 1 from public.blocks b where b.blocker = auth.uid() and b.blocked = c.author);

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
create policy posts_read on public.posts for select to authenticated using (not hidden or author = auth.uid() or public.is_admin());
drop policy if exists posts_insert on public.posts;
create policy posts_insert on public.posts for insert to authenticated with check (author = auth.uid() and not hidden);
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
create policy comments_insert on public.comments for insert to authenticated with check (author = auth.uid() and not hidden);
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

-- ───────────── Grants: nothing for anonymous visitors; columns users may change are limited ─────────────
revoke all on public.profiles, public.posts, public.likes, public.comments, public.saves, public.blocks, public.reports from anon;
revoke all on public.feed, public.comment_list from anon;
grant select, insert on public.profiles to authenticated;
revoke update on public.profiles from authenticated;
grant update (username, display_name, bio, avatar_path) on public.profiles to authenticated;   -- not is_admin
grant select, insert, delete on public.posts, public.likes, public.comments to authenticated;
grant select, insert, delete on public.saves, public.blocks to authenticated;
grant insert, select on public.reports to authenticated;
grant select on public.feed, public.comment_list to authenticated;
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
