// 17π calls helper (Supabase Edge Function). Two jobs, each works only once its secret is set by the project owner:
//  • ice  – gives a signed-in member short-lived relay (TURN) addresses, needed on many mobile networks.
//           Secrets: TURN_KEY_ID, TURN_KEY_API_TOKEN (Cloudflare Realtime TURN). Without them: public STUN only.
//  • push – wakes the other person's phone for a call or message they were just sent.
//           Secret: FIREBASE_SERVICE_ACCOUNT (the service-account JSON). The alert holds ids only, never any message text.
import { createClient } from "npm:@supabase/supabase-js@2";

const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type" };
const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });
const STUN = [{ urls: ["stun:stun.cloudflare.com:3478", "stun:stun.l.google.com:19302"] }];

const b64url = (b: Uint8Array | string) => {
  const bytes = typeof b === "string" ? new TextEncoder().encode(b) : b;
  return btoa(String.fromCharCode(...bytes)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
};
let cached: { token: string; until: number } | null = null;
async function googleToken(sa: { client_email: string; private_key: string }): Promise<string> {
  if (cached && cached.until > Date.now()) return cached.token;
  const now = Math.floor(Date.now() / 1000);
  const head = b64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = b64url(JSON.stringify({ iss: sa.client_email, scope: "https://www.googleapis.com/auth/firebase.messaging", aud: "https://oauth2.googleapis.com/token", iat: now, exp: now + 3600 }));
  const der = Uint8Array.from(atob(sa.private_key.replace(/-----[^-]+-----|\s/g, "")), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey("pkcs8", der, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const sig = new Uint8Array(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(`${head}.${claim}`)));
  const r = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST", headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion: `${head}.${claim}.${b64url(sig)}` }),
  });
  if (!r.ok) throw new Error("google_token");
  const t = await r.json();
  cached = { token: t.access_token, until: Date.now() + 50 * 60_000 };
  return cached.token;
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response(null, { headers: cors });
  if (req.method !== "POST") return json(405, { error: "POST only" });
  const url = Deno.env.get("SUPABASE_URL")!;
  const auth = req.headers.get("Authorization") ?? "";
  const member = createClient(url, Deno.env.get("SUPABASE_ANON_KEY")!, { global: { headers: { Authorization: auth } } });
  const { data: who } = await member.auth.getUser(auth.replace(/^Bearer /i, ""));
  const uid = who?.user?.id;
  if (!uid) return json(401, { error: "sign_in" });
  const { data: active } = await member.rpc("is_active_member");
  if (active !== true) return json(403, { error: "not_allowed" });
  let body: { action?: string; call_id?: number; message_id?: number };
  try { body = await req.json(); } catch { return json(400, { error: "bad_json" }); }

  if (body.action === "ice") {
    const id = Deno.env.get("TURN_KEY_ID"), token = Deno.env.get("TURN_KEY_API_TOKEN");
    if (!id || !token) return json(200, { iceServers: STUN, relay: false });
    const r = await fetch(`https://rtc.live.cloudflare.com/v1/turn/keys/${id}/credentials/generate-ice-servers`, {
      method: "POST", headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" }, body: JSON.stringify({ ttl: 7200 }),
    });
    if (!r.ok) return json(200, { iceServers: STUN, relay: false });
    const out = await r.json();
    return json(200, { iceServers: [...STUN, ...[out.iceServers].flat()], relay: true });
  }

  if (body.action === "push") {
    const raw = Deno.env.get("FIREBASE_SERVICE_ACCOUNT");
    if (!raw) return json(200, { sent: 0, configured: false });
    const db = createClient(url, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
    // only for something this member really just sent
    let to: string | null = null, kind = "";
    if (body.call_id) {
      const { data: c } = await db.from("calls").select("caller, callee, status, created_at").eq("id", body.call_id).maybeSingle();
      if (c && c.caller === uid && Date.now() - Date.parse(c.created_at) < 60_000) { to = c.callee; kind = c.status === "ringing" ? "call" : "call_end"; }
    } else if (body.message_id) {
      const { data: m } = await db.from("direct_messages").select("sender, recipient, created_at").eq("id", body.message_id).maybeSingle();
      if (m && m.sender === uid && Date.now() - Date.parse(m.created_at) < 60_000) { to = m.recipient; kind = "message"; }
    }
    if (!to) return json(404, { error: "nothing_to_send" });
    const { data: tokens } = await db.from("push_tokens").select("token").eq("user_id", to);
    const sa = JSON.parse(raw);
    const access = await googleToken(sa);
    let sent = 0;
    for (const { token } of tokens ?? []) {
      const r = await fetch(`https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`, {
        method: "POST", headers: { Authorization: `Bearer ${access}`, "Content-Type": "application/json" },
        body: JSON.stringify({ message: { token, data: { kind }, android: { priority: "HIGH", ttl: kind === "message" ? "86400s" : "40s" } } }),
      });
      if (r.ok) sent++;
      else if (r.status === 404) await db.from("push_tokens").delete().eq("token", token);   // app removed from that phone
    }
    return json(200, { sent, configured: true });
  }
  return json(400, { error: "unknown_action" });
});
