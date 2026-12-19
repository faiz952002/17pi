import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import vm from 'node:vm';

// Load the classic script the way the browser does.
const ctx = { globalThis: {} };
vm.runInNewContext(readFileSync(new URL('../src/lib/imagepolicy.js', import.meta.url), 'utf8'), ctx);
const P = ctx.globalThis.PiImage;

test('labels match the model and the apps', () => {
  assert.deepEqual([...P.LABELS], ['drawings', 'hentai', 'neutral', 'porn', 'sexy']);
});

test('five outputs map like ContentScores.fromFiveClass', () => {
  const s = P.scoresFromProbs([0.05, 0.10, 0.20, 0.50, 0.15]);
  assert.ok(Math.abs(s.explicit - 0.60) < 1e-9);
  assert.ok(Math.abs(s.suggestive - 0.15) < 1e-9);
  assert.ok(Math.abs(s.safe - 0.25) < 1e-9);
  assert.throws(() => P.scoresFromProbs([1, 0]));
});

test('standard and strict thresholds match the apps', () => {
  assert.equal(P.decide({ explicit: 0.80, suggestive: 0, safe: 0 }), 'BLOCK');
  assert.equal(P.decide({ explicit: 0.79, suggestive: 0, safe: 0 }), 'BLUR');
  assert.equal(P.decide({ explicit: 0.44, suggestive: 0.69, safe: 0 }), 'ALLOW');
  assert.equal(P.decide({ explicit: 0.10, suggestive: 0.70, safe: 0 }), 'BLUR');
  assert.equal(P.decide({ explicit: 0.65, suggestive: 0, safe: 0 }, true), 'BLOCK');
  assert.equal(P.decide({ explicit: 0.30, suggestive: 0, safe: 0 }, true), 'BLUR');
  assert.equal(P.decide({ explicit: 0.10, suggestive: 0.55, safe: 0 }, true), 'BLUR');
});

test('decisions never relax', () => {
  assert.equal(P.stricter('BLUR', 'ALLOW'), 'BLUR');
  assert.equal(P.stricter('BLUR', 'BLOCK'), 'BLOCK');
  assert.equal(P.stricter(undefined, 'ALLOW'), 'ALLOW');
});

test('only real-size, fetchable images are checked', () => {
  assert.ok(P.shouldCheck(48, 48));
  assert.ok(!P.shouldCheck(47, 300));
  assert.ok(P.checkableUrl('https://a.com/x.jpg'));
  assert.ok(P.checkableUrl('data:image/png;base64,AAA'));
  assert.ok(!P.checkableUrl('blob:https://a.com/123'));
  assert.ok(!P.checkableUrl('javascript:alert(1)'));
});

test('preprocessing: 0..1 RGB, transparent pixels become white', () => {
  const px = new Uint8ClampedArray(2 * 2 * 4);
  px.set([255, 0, 0, 255, 0, 0, 0, 0, 0, 128, 255, 255, 10, 20, 30, 255]);
  const out = P.toNhwc(px, 2);
  assert.deepEqual(Array.from(out.slice(0, 3)), [1, 0, 0]);
  assert.deepEqual(Array.from(out.slice(3, 6)), [1, 1, 1]); // fully transparent → white
  assert.ok(Math.abs(out[7] - 128 / 255) < 1e-6);
  assert.throws(() => P.toNhwc(new Uint8ClampedArray(8), 2));
});
