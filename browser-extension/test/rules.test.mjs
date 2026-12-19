import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { parseList, blockRules, safeSearchRules, validate, BLOCK_PAGE } from '../src/lib/rules.js';

test('parses plain lines, hosts-file lines and comments; rejects junk', () => {
  const d = parseList('# c\nExample.COM\n0.0.0.0 bad.example.org # x\nwww.foo.net\n*.bar.io\nbad host!\nlocalhost\n\n');
  assert.deepEqual(d, ['bad.example.org', 'bar.io', 'example.com', 'foo.net']);
});

test('the shared seed list parses into enough domains', () => {
  const d = parseList(readFileSync(new URL('../../app/src/main/assets/blocklists/seed.txt', import.meta.url), 'utf8'));
  assert.ok(d.length >= 30, `only ${d.length}`);
  assert.ok(d.includes('pornhub.com'));
});

test('block rules redirect pages to the blocked page and cancel everything else', () => {
  const [page, rest] = blockRules(['a.com', 'b.org']);
  assert.equal(page.action.redirect.extensionPath, BLOCK_PAGE);
  assert.deepEqual(page.condition.resourceTypes, ['main_frame', 'sub_frame']);
  assert.equal(rest.action.type, 'block');
  assert.deepEqual(rest.condition.excludedResourceTypes, ['main_frame', 'sub_frame']);
  assert.deepEqual(blockRules([]), []);
});

test('safe search rules match the right URLs and only those', () => {
  const rules = safeSearchRules();
  const re = (i) => new RegExp(rules[i].condition.regexFilter);
  assert.ok(re(0).test('https://www.google.com/search?q=x'));
  assert.ok(re(0).test('https://www.google.co.in/search?q=x'));
  assert.ok(re(0).test('https://www.google.com.pk/search?q=x'));
  assert.ok(!re(0).test('https://www.google.com/maps?q=x'));
  assert.ok(!re(0).test('https://evil.com/?u=https://www.google.com/search?q=x'));
  assert.ok(re(1).test('https://www.bing.com/images/search?q=x'));
  assert.ok(!re(1).test('https://www.bing.com/maps?q=x'));
  assert.ok(re(2).test('https://duckduckgo.com/?q=x'));
  const yt = rules[3];
  assert.equal(yt.action.requestHeaders[0].header, 'YouTube-Restrict');
  assert.ok(yt.condition.resourceTypes.includes('main_frame'), 'must cover page loads too');
});

test('block rules win over safe search rules', () => {
  const p = Math.min(...blockRules(['a.com']).map((r) => r.priority));
  assert.ok(p > Math.max(...safeSearchRules().map((r) => r.priority)));
});

test('validate catches duplicate ids and upper-case domains', () => {
  assert.throws(() => validate([...blockRules(['a.com']), ...blockRules(['b.com'])]), /duplicate/);
  assert.throws(() => validate(blockRules(['A.com'])), /lower case/);
  validate([...blockRules(['a.com']), ...safeSearchRules()]);
});
