// 17π payments on Firebase Cloud Functions (asia-south1, Mumbai).
// Secrets are set by the owner with `firebase functions:secrets:set NAME` — never in code or chat.
import { onCall, onRequest, HttpsError } from 'firebase-functions/v2/https';
import { defineSecret, defineString } from 'firebase-functions/params';
import { initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { makeCore, ApiError } from './src/core.js';
import { razorpayApi } from './src/razorpayApi.js';
import { firestoreStore } from './src/store.js';

initializeApp();
const KEY_ID = defineSecret('RAZORPAY_KEY_ID');
const KEY_SECRET = defineSecret('RAZORPAY_KEY_SECRET');
const WEBHOOK_SECRET = defineSecret('RAZORPAY_WEBHOOK_SECRET');
const PLAN_ID = defineString('RAZORPAY_PLAN_ID', { default: '' });
const opts = { region: 'asia-south1', secrets: [KEY_ID, KEY_SECRET, WEBHOOK_SECRET], maxInstances: 5 };

function core() {
  return makeCore({
    razorpay: razorpayApi({ keyId: KEY_ID.value(), keySecret: KEY_SECRET.value() }),
    store: firestoreStore(getFirestore()),
    keyId: KEY_ID.value(), keySecret: KEY_SECRET.value(),
    webhookSecret: WEBHOOK_SECRET.value(), planId: PLAN_ID.value(),
  });
}

const wrap = (fn) => async (req) => {
  try { return await fn(req.auth?.uid, req.data || {}); }
  catch (e) {
    if (e instanceof ApiError) throw new HttpsError(e.code, e.message);
    console.error(e); throw new HttpsError('internal', 'Something went wrong. Please try again.');
  }
};

// Callable functions require a signed-in Firebase user (Google sign-in) and App Check is recommended.
export const createSubscription = onCall(opts, wrap((uid) => core().createSubscription(uid)));
export const confirmPayment = onCall(opts, wrap((uid, d) => core().confirmPayment(uid, d)));
export const getEntitlement = onCall(opts, wrap((uid) => core().getEntitlement(uid)));

export const razorpayWebhook = onRequest({ ...opts, invoker: 'public' }, async (req, res) => {
  if (req.method !== 'POST') { res.status(405).end(); return; }
  try {
    const raw = req.rawBody?.toString('utf8') || '';
    const out = await core().handleWebhook(raw, req.get('X-Razorpay-Signature'), req.get('X-Razorpay-Event-Id'));
    res.status(200).json(out);
  } catch (e) {
    if (e instanceof ApiError) { res.status(400).json({ error: 'bad signature' }); return; }
    console.error(e); res.status(500).end(); // Razorpay retries on 5xx
  }
});
