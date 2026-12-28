# 17π Saathi (AI support chat)

- App: Development → Mind & Health → "Talk to 17π Saathi". Needs a community sign-in.
- Server: Supabase Edge Function `server/supabase/functions/support-chat`. It calls the Anthropic API with a key that
  lives only in Supabase secrets. Conversations are not stored; only a per-day count (40 messages) in `support_chat_usage`.
- Crisis words (English, Hindi, Hinglish; core-engine `CrisisCheck`) show Tele-MANAS 14416 and 112 at once, before the AI answers.
- Until the owner switches it on, the app says "not switched on yet" (no fake replies).

## Switching it on (owner, once)
1. Run the latest `server/supabase/schema.sql` in Supabase → SQL Editor.
2. Supabase → Edge Functions → Secrets: add `ANTHROPIC_API_KEY` (from console.anthropic.com). Never put it in the repo or the app.
3. GitHub → Settings → Secrets → Actions: add `SUPABASE_ACCESS_TOKEN` (Supabase → Account → Access tokens) and `SUPABASE_PROJECT_REF` (the id in the project URL).
4. GitHub → Actions → "Deploy support chat" → Run workflow.
