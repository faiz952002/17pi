import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createHmac } from 'node:crypto';
import { verifyWebhook, verifySubscriptionPayment, entitlementFromEvent, PLAN } from '../lib/razorpay.js';

const sign = (s, d) => createHmac('sha256', s).update(d).digest('hex');

test('plan is 29 rupees a month with a 7 day trial', () => {
  assert.deepEqual(PLAN, { priceInr: 29, period: 'monthly', trialDays: 7 });
});

test('webhook signature: only the exact body with the right secret passes', () => {
  const body = '{"event":"subscription.charged"}';
  const sig = sign('whsec', body);
  assert.ok(verifyWebhook(body, sig, 'whsec'));
  assert.ok(verifyWebhook(body, sig.toUpperCase(), 'whsec'));
  assert.ok(!verifyWebhook(body + ' ', sig, 'whsec'));
  assert.ok(!verifyWebhook(body, sig, 'other'));
  assert.ok(!verifyWebhook(body, 'zz', 'whsec'));
  assert.ok(!verifyWebhook(body, undefined, 'whsec'));
  assert.ok(!verifyWebhook(body, sig, ''));
});

test('checkout signature for a subscription', () => {
  const sig = sign('keysec', 'pay_1|sub_1');
  assert.ok(verifySubscriptionPayment({ paymentId: 'pay_1', subscriptionId: 'sub_1', signature: sig }, 'keysec'));
  assert.ok(!verifySubscriptionPayment({ paymentId: 'pay_1', subscriptionId: 'sub_2', signature: sig }, 'keysec'));
  assert.ok(!verifySubscriptionPayment({ paymentId: 'pay_1', subscriptionId: 'sub_1', signature: sig }, ''));
});

test('events map to access', () => {
  const ev = (event, end = 1767225600) => ({ event, payload: { subscription: { entity: { id: 'sub_9', current_end: end } } } });
  assert.deepEqual(entitlementFromEvent(ev('subscription.charged')), { subscriptionId: 'sub_9', paidUntil: 1767225600000, status: 'active' });
  assert.equal(entitlementFromEvent(ev('subscription.pending')).status, 'pending');
  assert.equal(entitlementFromEvent(ev('subscription.cancelled')).status, 'ended');
  assert.equal(entitlementFromEvent(ev('payment.captured')), null);
  assert.equal(entitlementFromEvent({ event: 'subscription.charged', payload: {} }), null);
});
