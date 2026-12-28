// 17π support chat (Supabase Edge Function). The Anthropic API key lives only in this function's secrets
// (ANTHROPIC_API_KEY, set by the project owner in Supabase); the app never sees it.
// Messages are not stored: the app sends the recent conversation, this function answers and forgets it.
import { createClient } from "npm:@supabase/supabase-js@2";

const MODEL = Deno.env.get("SUPPORT_CHAT_MODEL") ?? "claude-haiku-5-5";
const MAX_TURNS = 20;
const MAX_CHARS = 2000;

const SYSTEM = `You are "17π Saathi", a warm, non-judgmental support companion inside 17π, an app that helps people quit porn and build better habits.
- You are not a therapist or doctor and do not diagnose. Say so if asked, and suggest a professional for ongoing problems.
- Listen first. Reflect feelings briefly, then offer one or two small, practical steps (breathing, leaving the room, drinking water, a walk, calling a friend, the 17π breathing or focus tools).
- No shame. A slip is not failure.
- Reply in the user's language and script (Hindi, English or Hinglish). Keep replies short: 2–5 sentences.
- Never describe sexual content, even if asked.
- If the user mentions suicide, self-harm, wanting to die, or being in danger: respond with care, urge them to contact help now — Tele-MANAS 14416 (free, 24×7, India) or emergency 112 — and to reach a trusted person. Stay with them in the conversation.`;

const COACH = `You are the "17π Life Coach", a supportive, practical personal-growth coach inside 17π.
- The user shares a summary of what they recorded in the app (habits, tasks, goals, time). Use ONLY that summary and what they say; never claim to know activity that is not in it. If something is missing, ask.
- Help them set realistic goals, break them into small daily actions, overcome procrastination, and build habits that fit their life.
- When asked, write a short weekly summary: what went well, one area to improve, and 2–3 concrete actions for next week.
- Be respectful, encouraging and non-judgmental. Never shame missed days. Keep replies short (3–8 sentences or a short list).
- Not medical, financial or legal advice. For health, money or legal decisions, suggest a qualified professional.
- Reply in the user's language and script (Hindi, English or Hinglish).`;

const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type" };
const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response(null, { headers: cors });
  if (req.method !== "POST") return json(405, { error: "POST only" });
  const apiKey = Deno.env.get("ANTHROPIC_API_KEY");
  if (!apiKey) return json(503, { error: "not_configured" });

  const auth = req.headers.get("Authorization") ?? "";
  const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_ANON_KEY")!, { global: { headers: { Authorization: auth } } });
  // daily limit per member (also proves the caller is a signed-in member)
  const { data: allowed, error } = await db.rpc("support_chat_take");
  if (error) return json(401, { error: "sign_in" });
  if (!allowed) return json(429, { error: "daily_limit" });

  let body: { messages?: { role: string; text: string }[]; mode?: string; context?: string };
  try { body = await req.json(); } catch { return json(400, { error: "bad_json" }); }
  const messages = (body.messages ?? [])
    .filter((m) => (m.role === "user" || m.role === "assistant") && typeof m.text === "string" && m.text.trim())
    .slice(-MAX_TURNS)
    .map((m) => ({ role: m.role, content: m.text.slice(0, MAX_CHARS) }));
  while (messages.length && messages[0].role !== "user") messages.shift();
  if (!messages.length || messages[messages.length - 1].role !== "user") return json(400, { error: "no_message" });

  const r = await fetch("https://api.anthropic.com/v1/messages", {
    method: "POST",
    headers: { "x-api-key": apiKey, "anthropic-version": "2023-06-01", "content-type": "application/json" },
    body: JSON.stringify({
      model: MODEL, max_tokens: body.mode === "coach" ? 700 : 400,
      system: body.mode === "coach" ? COACH + (body.context ? `\n\nThe user's recorded summary (shared by them with consent):\n${String(body.context).slice(0, 4000)}` : "") : SYSTEM,
      messages,
    }),
  });
  if (!r.ok) return json(502, { error: "ai_unavailable" });
  const out = await r.json();
  const text = (out.content ?? []).filter((c: { type: string }) => c.type === "text").map((c: { text: string }) => c.text).join("\n").trim();
  return json(200, { text });
});
