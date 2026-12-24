// 17π payments: Razorpay checks that must run on the server (never in the app).
// The key secret and webhook secret live only in the server's environment variables.
import { createHmac, timingSafeEqual } from 'node:crypto';

export const PLAN = { priceInr: 29, period: 'monthly', trialDays: 7 };

function safeEqualHex(a, b) {
  if (typeof a !== 'string' || typeof b !== 'string' || a.length !== b.length || !/^[0-9a-f]+$/i.test(b)) return false;
  return timingSafeEqual(Buffer.from(a, 'hex'), Buffer.from(b.toLowerCase(), 'hex'));
}

const hmac = (secret, data) => createHmac('sha256', secret).update(data).digest('hex');

/** Webhook: HMAC-SHA256 of the exact raw body with the webhook secret = X-Razorpay-Signature header. */
export function verifyWebhook(rawBody, signature, webhookSecret) {
  if (!webhookSecret || !rawBody) return false;
  return safeEqualHex(hmac(webhookSecret, rawBody), signature);
}

/** Checkout result for a subscription: HMAC-SHA256(payment_id + "|" + subscription_id) with the key secret. */
export function verifySubscriptionPayment({ paymentId, subscriptionId, signature }, keySecret) {
  if (!keySecret || !paymentId || !subscriptionId) return false;
  return safeEqualHex(hmac(keySecret, `${paymentId}|${subscriptionId}`), signature);
}

/**
 * Turns a verified webhook event into what the app needs: which subscription, and until when it is paid.
 * Returns null for events that do not change access.
 */
export function entitlementFromEvent(event) {
  const sub = event?.payload?.subscription?.entity;
  if (!sub || typeof sub.id !== 'string') return null;
  const until = Number.isFinite(sub.current_end) ? sub.current_end * 1000 : null;
  switch (event.event) {
    case 'subscription.activated':
    case 'subscription.charged':
    case 'subscription.resumed':
      return { subscriptionId: sub.id, paidUntil: until, status: 'active' };
    case 'subscription.pending':
      return { subscriptionId: sub.id, paidUntil: until, status: 'pending' }; // renewal failed, retrying: app gives grace days
    case 'subscription.halted':
    case 'subscription.cancelled':
    case 'subscription.completed':
      return { subscriptionId: sub.id, paidUntil: until, status: 'ended' }; // paid time already used stays valid until paidUntil
    default:
      return null;
  }
}
