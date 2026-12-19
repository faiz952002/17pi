// Phase 3.2 — keeps images blurred until the 17π model has checked them.
// Runs at document_start in every page. It reads image addresses only (to have them checked);
// it never reads text, forms or anything you type, and sends nothing off this device.
/* global PiImage */
(() => {
  if (window.__pi17images) return;
  window.__pi17images = true;

  const ATTR = 'data-pi17';
  const blockedTile = chrome.runtime.getURL('icons/blocked-image.svg');
  const style = document.createElement('style');
  style.textContent = `
    html:not([data-pi17-off]) img:not([${ATTR}]) { filter: blur(24px) !important; }
    img[${ATTR}="BLUR"] { filter: blur(28px) !important; }
    img[${ATTR}="BLOCK"] { content: url("${blockedTile}") !important; filter: none !important; object-fit: contain !important; background: #f1f8f4 !important; }
  `;
  (document.head || document.documentElement).appendChild(style);

  const decided = new Map(); // url → level, for this page; never relaxed
  const queue = [];
  let active = 0;
  const MAX_ACTIVE = 4;
  const TIMEOUT_MS = 15000;
  let enabled = true;

  function mark(img, level, url) {
    img.dataset.pi17src = url;
    img.setAttribute(ATTR, level);
  }

  function consider(img) {
    if (!enabled) return;
    const url = img.currentSrc || img.src;
    if (!url) return;
    if (img.getAttribute(ATTR) && img.dataset.pi17src === url) return;
    if (!img.complete || !img.naturalWidth) {
      if (!img.__pi17wait) {
        img.__pi17wait = true;
        img.addEventListener('load', () => { img.__pi17wait = false; consider(img); }, { once: true });
        // A broken image shows nothing; it does not need to stay blurred.
        img.addEventListener('error', () => { img.__pi17wait = false; mark(img, 'ALLOW', url); }, { once: true });
      }
      return;
    }
    if (!PiImage.shouldCheck(img.naturalWidth, img.naturalHeight)) return mark(img, 'ALLOW', url);
    // Images the extension cannot fetch itself (blob:, ...) are not checked: shown, and counted as unchecked.
    if (!PiImage.checkableUrl(url)) { img.dataset.pi17unchecked = '1'; return mark(img, 'ALLOW', url); }
    if (decided.has(url)) return mark(img, decided.get(url), url);
    if (queue.some(([i, u]) => i === img && u === url)) return;
    queue.push([img, url]);
    pump();
  }

  function pump() {
    while (active < MAX_ACTIVE && queue.length) {
      const [img, url] = queue.shift();
      if (decided.has(url)) { mark(img, decided.get(url), url); continue; }
      active++;
      const timeout = new Promise((r) => setTimeout(() => r({ level: 'ALLOW', error: 'timeout' }), TIMEOUT_MS));
      Promise.race([chrome.runtime.sendMessage({ type: 'classify', url }), timeout])
        .catch((e) => ({ level: 'ALLOW', error: String(e) }))
        .then((r) => {
          const level = PiImage.stricter(decided.get(url), (r && r.level) || 'ALLOW');
          if (!(r && r.error)) decided.set(url, level);
          // Every <img> showing this address gets the decision (the same picture can appear several times).
          for (const i of document.querySelectorAll('img')) {
            if ((i.currentSrc || i.src) === url) mark(i, level, url);
          }
          if (r && r.error) img.dataset.pi17unchecked = '1';
        })
        .finally(() => { active--; pump(); });
    }
  }

  function scan(root) {
    if (root.tagName === 'IMG') consider(root);
    else if (root.querySelectorAll) root.querySelectorAll('img').forEach(consider);
  }

  const observer = new MutationObserver((records) => {
    for (const r of records) {
      if (r.type === 'attributes') {
        // A new address (lazy loading, carousels): blur again and check the new picture.
        if (r.target.tagName === 'IMG') { r.target.removeAttribute(ATTR); consider(r.target); }
      } else {
        r.addedNodes.forEach((n) => n.nodeType === 1 && scan(n));
      }
    }
  });

  function start() {
    observer.observe(document.documentElement, { childList: true, subtree: true, attributes: true, attributeFilter: ['src', 'srcset'] });
    scan(document.documentElement);
    document.addEventListener('DOMContentLoaded', () => scan(document.documentElement), { once: true });
  }

  function setEnabled(on) {
    enabled = on;
    document.documentElement.toggleAttribute('data-pi17-off', !on);
    if (on) scan(document.documentElement);
  }

  start();
  chrome.storage.local.get({ imageAI: true }).then((s) => setEnabled(s.imageAI !== false), () => {});
  chrome.storage.onChanged.addListener((c, area) => {
    if (area === 'local' && c.imageAI) setEnabled(c.imageAI.newValue !== false);
  });
})();
