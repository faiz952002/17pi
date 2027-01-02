# Messages and calls: server set-up

1. **Needed.** Supabase → SQL Editor → run `server/supabase/schema.sql` (safe to run again). Messages and calls work after this while both people have 17π open.
2. **Calls that ring with the app closed.** Deploy the Edge Function `server/supabase/functions/calls/index.ts` as `calls`, then in Supabase → Edge Functions → Secrets add `FIREBASE_SERVICE_ACCOUNT`: the JSON from Firebase → Project settings → Service accounts → Generate new private key (project in `app/firebase.properties`).
3. **Calls between difficult mobile networks.** Add `TURN_KEY_ID` and `TURN_KEY_API_TOKEN` from Cloudflare → Realtime → TURN Server to the same secrets. Without them only direct connections work.

Secrets go only into Supabase, never into this repository or a chat.

How it works: both people must follow each other. Call sound and video go phone to phone (WebRTC, encrypted); when TURN is used, the relay passes on encrypted data only. The server keeps messages, call times and results; connection details are deleted when a call ends. Alerts carry no names or message text.
