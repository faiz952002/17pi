// Phase 3.1 — 17π browser extension: declarativeNetRequest rules.
// Pure functions, shared by the build script and the tests. The browser applies the rules itself:
// the extension never reads pages, history or what you type.

/** Same list format as the Android/Windows apps: one domain per line, "#" comments, hosts-file lines allowed. */
export function parseList(text) {
  const out = new Set();
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.replace(/#.*/, '').trim();
    if (!line) continue;
    const parts = line.split(/\s+/);
    // "0.0.0.0 example.com" (hosts file) or "example.com"
    const name = (parts.length >= 2 && /^(0\.0\.0\.0|127\.0\.0\.1|::1?)$/.test(parts[0]) ? parts[1] : parts.length === 1 ? parts[0] : '')
      .toLowerCase()
      .replace(/\.$/, '')
      .replace(/^\*\./, '')
      .replace(/^www\./, '');
    if (/^(?=.{1,253}$)([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$/.test(name)) out.add(name);
  }
  return [...out].sort();
}

export const BLOCK_PAGE = '/blocked.html';

/**
 * Block rules. Pages (main_frame/sub_frame) go to the 17π blocked page; everything else from those
 * domains (images, video, scripts) is cancelled. requestDomains also matches every subdomain.
 */
export function blockRules(domains, firstId = 1) {
  if (domains.length === 0) return [];
  return [
    {
      id: firstId,
      priority: 2,
      action: { type: 'redirect', redirect: { extensionPath: BLOCK_PAGE } },
      condition: { requestDomains: domains, resourceTypes: ['main_frame', 'sub_frame'] },
    },
    {
      id: firstId + 1,
      priority: 2,
      action: { type: 'block' },
      // No resourceTypes: every type except main_frame (sub_frame is redirected above with the same priority).
      condition: { requestDomains: domains, excludedResourceTypes: ['main_frame', 'sub_frame'] },
    },
  ];
}

const PAGE_TYPES = ['main_frame', 'sub_frame'];
const ALL_TYPES = ['main_frame', 'sub_frame', 'xmlhttprequest', 'media', 'image', 'script', 'other'];

/** Safe Search: the same four services the DNS filter covers. */
export function safeSearchRules(firstId = 100) {
  const param = (id, regexFilter, key, value) => ({
    id,
    priority: 1,
    action: { type: 'redirect', redirect: { transform: { queryTransform: { addOrReplaceParams: [{ key, value }] } } } },
    condition: { regexFilter, resourceTypes: PAGE_TYPES },
  });
  return [
    // Google search on any Google country domain (google.com, google.co.in, google.com.pk ...).
    param(firstId, '^https://(www\\.)?google\\.[a-z]{2,3}(\\.[a-z]{2})?/(search|images)\\?', 'safe', 'active'),
    // Bing web, image and video search.
    param(firstId + 1, '^https://(www\\.)?bing\\.com/(search|images/search|videos/search)\\?', 'adlt', 'strict'),
    // DuckDuckGo results.
    param(firstId + 2, '^https://(www\\.|safe\\.)?duckduckgo\\.com/\\?', 'kp', '1'),
    // YouTube Restricted Mode, the method Google documents for networks: a request header.
    {
      id: firstId + 3,
      priority: 1,
      action: {
        type: 'modifyHeaders',
        requestHeaders: [{ header: 'YouTube-Restrict', operation: 'set', value: 'Strict' }],
      },
      condition: {
        requestDomains: ['youtube.com', 'youtubei.googleapis.com', 'youtube.googleapis.com', 'youtube-nocookie.com'],
        resourceTypes: ALL_TYPES,
      },
    },
  ];
}

/** Checks the limits Chrome enforces, so a broken ruleset fails the build instead of failing silently. */
export function validate(rules) {
  const ids = new Set();
  for (const r of rules) {
    if (!Number.isInteger(r.id) || r.id < 1) throw new Error(`bad id ${r.id}`);
    if (ids.has(r.id)) throw new Error(`duplicate id ${r.id}`);
    ids.add(r.id);
    const c = r.condition;
    if (!c) throw new Error(`rule ${r.id}: no condition`);
    if (c.regexFilter && c.regexFilter.length > 2000) throw new Error(`rule ${r.id}: regex too long`);
    if (c.requestDomains && c.requestDomains.some((d) => d !== d.toLowerCase())) throw new Error(`rule ${r.id}: domains must be lower case`);
  }
  return rules;
}
