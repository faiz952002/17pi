// 17π subscription logic, independent of Firebase so it is fully unit-tested.
// Rules: a user is "paid" only from data Razorpay itself confirmed (verified signature or a fetch
// from Razorpay's API). Paid time is never shortened by a late or repeated event.
import { verifyWebhook, verifySubscriptionPayment, entitlementFromEvent } from './razorpay.js';

export class ApiError extends Error {
  constructor(code, message) { super(message); this.code = code; }
}

const ACTIVE = new Set(['active', 'authenticated']);

export function makeCore({ razorpay, store, keyId, keySecret, webhookSecret, planId, now = () => Date.now() }) {
  async function setPaid(uid, subscriptionId, status, paidUntil) {
    const user = (await store.getUser(uid)) || {};
    const keep = Number(user.paidUntil) || 0;
    const until = Math.max(keep, Number(paidUntil) || 0); // never shorten paid time
    await store.setUser(uid, { subscriptionId, status, paidUntil: until, updatedAt: now() });
    return { subscriptionId, status, paidUntil: until };
  }

  return {
    async createSubscription(uid) {
      if (!uid) throw new ApiError('unauthenticated', 'Sign in first.');
      if (!planId) throw new ApiError('failed-precondition', 'Payments are not set up yet.');
      const user = (await store.getUser(uid)) || {};
      if (user.status === 'active' && Number(user.paidUntil) > now()) {
        return { alreadyActive: true, paidUntil: user.paidUntil };
      }
      const sub = await razorpay.createSubscription({ planId, uid });
      await store.setSub(sub.id, { uid, createdAt: now() });
      await store.setUser(uid, { subscriptionId: sub.id, status: 'created', updatedAt: now() });
      return { subscriptionId: sub.id, keyId };
    },

    async confirmPayment(uid, { paymentId, subscriptionId, signature } = {}) {
      if (!uid) throw new ApiError('unauthenticated', 'Sign in first.');
      if (!verifySubscriptionPayment({ paymentId, subscriptionId, signature }, keySecret)) {
        throw new ApiError('permission-denied', 'Payment could not be verified.');
      }
      const owner = await store.getSub(subscriptionId);
      if (!owner || owner.uid !== uid) throw new ApiError('permission-denied', 'This subscription belongs to another account.');
      // Ask Razorpay for the real state instead of trusting anything sent by the phone.
      const s = await razorpay.fetchSubscription(subscriptionId);
      if (s?.notes?.uid !== uid) throw new ApiError('permission-denied', 'Subscription does not match this account.');
      if (!ACTIVE.has(s.status)) return { subscriptionId, status: s.status, paidUntil: 0 };
      return setPaid(uid, subscriptionId, 'active', Number(s.current_end) * 1000);
    },

    /** Razorpay webhook. Returns a short result; throws only for a bad signature. */
    async handleWebhook(rawBody, signature, eventId) {
      if (!verifyWebhook(rawBody, signature, webhookSecret)) throw new ApiError('permission-denied', 'bad signature');
      if (eventId && !(await store.markEvent(eventId))) return { result: 'duplicate' };
      let event;
      try { event = JSON.parse(rawBody); } catch { return { result: 'ignored' }; }
      const e = entitlementFromEvent(event);
      if (!e) return { result: 'ignored' };
      const noted = event?.payload?.subscription?.entity?.notes?.uid;
      const owner = await store.getSub(e.subscriptionId);
      const uid = owner?.uid || noted;
      if (!uid) return { result: 'unknown-subscription' };
      if (owner && noted && owner.uid !== noted) return { result: 'owner-mismatch' };
      if (e.status === 'active' || e.status === 'pending') {
        await setPaid(uid, e.subscriptionId, e.status, e.paidUntil);
      } else {
        // Ended: keep the time already paid for, mark as ended.
        await store.setUser(uid, { subscriptionId: e.subscriptionId, status: 'ended', updatedAt: now() });
      }
      return { result: 'ok', uid };
    },

    async getEntitlement(uid) {
      if (!uid) throw new ApiError('unauthenticated', 'Sign in first.');
      const u = (await store.getUser(uid)) || {};
      return { status: u.status || 'none', paidUntil: Number(u.paidUntil) || 0, subscriptionId: u.subscriptionId || null };
    },
  };
}
