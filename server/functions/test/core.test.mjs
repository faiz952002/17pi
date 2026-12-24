import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createHmac } from 'node:crypto';
import { makeCore } from '../src/core.js';
import { memoryStore } from '../src/store.js';

const KEY = 'test_key_secret', WH = 'test_webhook_secret';
const sig = (s, d) => createHmac('sha256', s).update(d).digest('hex');
const DAY = 86_400_000, NOW = 1_800_000_000_000;

function setup(subState = {}) {
  const store = memoryStore();
  const remote = new Map();
  let n = 0;
  const razorpay = {
    async createSubscription({ planId, uid }) { const id = `sub_${++n}`; remote.set(id, { id, status: 'created', notes: { uid }, plan_id: planId }); return remote.get(id); },
    async fetchSubscription(id) { return { ...remote.get(id), ...subState }; },
  };
  const core = makeCore({ razorpay, store, keyId: 'rzp_test_x', keySecret: KEY, webhookSecret: WH, planId: 'plan_29', now: () => NOW });
  return { core, store, remote };
}

const event = (type, subId, uid, endSec) => JSON.stringify({ event: type, payload: { subscription: { entity: { id: subId, current_end: endSec, notes: { uid } } } } });

test('needs sign-in and a plan', async () => {
  const { core } = setup();
  await assert.rejects(core.createSubscription(null), { code: 'unauthenticated' });
  const c2 = makeCore({ razorpay: {}, store: memoryStore(), planId: '' });
  await assert.rejects(c2.createSubscription('u1'), { code: 'failed-precondition' });
});

test('checkout confirm: valid signature + Razorpay says active -> paid', async () => {
  const end = NOW / 1000 + 30 * 86400;
  const { core, store } = setup({ status: 'active', current_end: end });
  const { subscriptionId, keyId } = await core.createSubscription('u1');
  assert.equal(keyId, 'rzp_test_x');
  const r = await core.confirmPayment('u1', { paymentId: 'pay_1', subscriptionId, signature: sig(KEY, `pay_1|${subscriptionId}`) });
  assert.equal(r.status, 'active');
  assert.equal(r.paidUntil, end * 1000);
  assert.equal((await core.getEntitlement('u1')).paidUntil, end * 1000);
});

test('checkout confirm rejects fake signature and another user', async () => {
  const { core } = setup({ status: 'active', current_end: NOW / 1000 + 86400 });
  const { subscriptionId } = await core.createSubscription('u1');
  await assert.rejects(core.confirmPayment('u1', { paymentId: 'pay_1', subscriptionId, signature: 'ab'.repeat(32) }), { code: 'permission-denied' });
  await assert.rejects(core.confirmPayment('u2', { paymentId: 'pay_1', subscriptionId, signature: sig(KEY, `pay_1|${subscriptionId}`) }), { code: 'permission-denied' });
  assert.equal((await core.getEntitlement('u2')).paidUntil, 0);
});

test('checkout confirm does not grant access if Razorpay has not activated it', async () => {
  const { core } = setup({ status: 'created' });
  const { subscriptionId } = await core.createSubscription('u1');
  const r = await core.confirmPayment('u1', { paymentId: 'p', subscriptionId, signature: sig(KEY, `p|${subscriptionId}`) });
  assert.equal(r.paidUntil, 0);
});

test('webhook: bad signature rejected; renewal extends; duplicate ignored; late event never shortens', async () => {
  const { core } = setup();
  const { subscriptionId } = await core.createSubscription('u1');
  const e1 = event('subscription.charged', subscriptionId, 'u1', NOW / 1000 + 30 * 86400);
  await assert.rejects(core.handleWebhook(e1, 'ab'.repeat(32), 'evt_1'), { code: 'permission-denied' });
  assert.equal((await core.handleWebhook(e1, sig(WH, e1), 'evt_1')).result, 'ok');
  assert.equal((await core.handleWebhook(e1, sig(WH, e1), 'evt_1')).result, 'duplicate');
  const e2 = event('subscription.charged', subscriptionId, 'u1', NOW / 1000 + 60 * 86400);
  await core.handleWebhook(e2, sig(WH, e2), 'evt_2');
  assert.equal((await core.getEntitlement('u1')).paidUntil, NOW + 60 * DAY);
  await core.handleWebhook(e1, sig(WH, e1), 'evt_old'); // older event delivered late
  assert.equal((await core.getEntitlement('u1')).paidUntil, NOW + 60 * DAY);
});

test('webhook: cancel keeps paid time, marks ended; unknown/mismatched owners ignored', async () => {
  const { core } = setup();
  const { subscriptionId } = await core.createSubscription('u1');
  const paid = event('subscription.activated', subscriptionId, 'u1', NOW / 1000 + 30 * 86400);
  await core.handleWebhook(paid, sig(WH, paid), 'a');
  const cancel = event('subscription.cancelled', subscriptionId, 'u1', NOW / 1000 + 30 * 86400);
  await core.handleWebhook(cancel, sig(WH, cancel), 'b');
  const ent = await core.getEntitlement('u1');
  assert.equal(ent.status, 'ended');
  assert.equal(ent.paidUntil, NOW + 30 * DAY);
  const steal = event('subscription.charged', subscriptionId, 'attacker', NOW / 1000 + 999 * 86400);
  assert.equal((await core.handleWebhook(steal, sig(WH, steal), 'c')).result, 'owner-mismatch');
  const other = event('payment.captured', subscriptionId, 'u1', 0);
  assert.equal((await core.handleWebhook(other, sig(WH, other), 'd')).result, 'ignored');
});
