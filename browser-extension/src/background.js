// Phase 3.2 — routes image checks to the model and keeps the numbers (counts only).
// Chrome: service worker; the model runs in an offscreen document. Firefox: background page runs it directly.
/* global PiClassifier */
const hasOffscreen = typeof chrome.offscreen !== 'undefined';
let creating = null;

async function ensureOffscreen() {
  if (await chrome.offscreen.hasDocument()) return;
  creating = creating || chrome.offscreen.createDocument({
    url: 'offscreen.html',
    reasons: ['BLOBS'],
    justification: 'Runs the 17pi image model on this device to blur explicit images.',
  });
  try { await creating; } finally { creating = null; }
}

async function settings() {
  const s = await chrome.storage.local.get({ imageAI: true, strict: false, testForceLevel: null });
  // A forced level is only honoured for unpacked (development) installs: it exists for automated tests.
  if (s.testForceLevel) {
    const self = await chrome.management.getSelf().catch(() => null);
    if (!self || self.installType !== 'development') s.testForceLevel = null;
  }
  return s;
}

async function classify(url) {
  const s = await settings();
  if (!s.imageAI) return { level: 'ALLOW', off: true };
  const r = hasOffscreen
    ? (await ensureOffscreen(), await chrome.runtime.sendMessage({ target: 'offscreen', type: 'classify', url, strict: s.strict }))
    : await PiClassifier.classify(url, s.strict).catch((e) => ({ error: String(e && e.message || e) }));
  if (!r || r.error) return { level: 'ALLOW', error: (r && r.error) || 'no answer' };
  const level = s.testForceLevel || r.level;
  if (!r.cached && level !== 'ALLOW') {
    const key = level === 'BLOCK' ? 'imagesBlocked' : 'imagesBlurred';
    const c = await chrome.storage.local.get({ [key]: 0 });
    await chrome.storage.local.set({ [key]: c[key] + 1 });
  }
  return { ...r, level };
}

chrome.runtime.onMessage.addListener((msg, _sender, send) => {
  if (msg && msg.type === 'classify' && !msg.target) {
    classify(String(msg.url)).then(send, (e) => send({ level: 'ALLOW', error: String(e) }));
    return true;
  }
  return false;
});
