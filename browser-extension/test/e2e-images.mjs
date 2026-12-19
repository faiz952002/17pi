// Phase 3.2 end-to-end: image checking in a real Chrome. Uses only synthetic images (colours/gradients).
// Works with the real model (CI) and with the PI17_STUB_AI test build (local plumbing check).
// Usage: node test/e2e-images.mjs <chrome>
import http from 'node:http';
import { resolve } from 'node:path';
import { launch, sleep, png } from './cdp.mjs';

const chromePath = process.argv[2] || process.env.CHROME_PATH || 'google-chrome';
const ext = resolve(new URL('../dist/chrome', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1'));

const images = {
  'sky.png': png(320, 240, (x, y) => [80 + y / 4, 140 + y / 5, 230, 255]),
  'paper.png': png(300, 300, () => [250, 250, 245, 255]),
  'grass.png': png(400, 200, (x, y) => [40, 120 + (x % 40), 50, 255]),
  'tiny.png': png(20, 20, () => [255, 0, 0, 255]),
  'red.png': png(300, 200, () => [230, 20, 20, 255]), // stub: "explicit"
  'orange.png': png(300, 200, () => [240, 150, 30, 255]), // stub: "suggestive"
  'later.png': png(300, 200, (x) => [200, 200, 255 - x / 2, 255]),
};
// page.html?v=X gives every image address a ?v=X suffix, so a test can use images the model has not seen yet.
const page = (v) => `<!doctype html><title>17pi image test</title>
<img id="sky" src="sky.png${v}"><img id="paper" src="paper.png${v}"><img id="grass" src="grass.png${v}">
<img id="tiny" src="tiny.png${v}"><img id="slow" src="slow.png${v}"><img id="red" src="red.png${v}"><img id="orange" src="orange.png${v}">`;

const server = http.createServer(async (req, res) => {
  const [path, query] = req.url.split('?');
  const name = path.slice(1);
  if (name === '' || name === 'page.html') { res.writeHead(200, { 'content-type': 'text/html' }); return res.end(page(query ? '?' + query : '')); }
  if (name === 'slow.png') { await sleep(3000); res.writeHead(200, { 'content-type': 'image/png' }); return res.end(images['sky.png']); }
  if (images[name]) { res.writeHead(200, { 'content-type': 'image/png', 'cache-control': 'max-age=60' }); return res.end(images[name]); }
  res.writeHead(404); res.end();
});
await new Promise((r) => server.listen(0, '127.0.0.1', r));
const origin = `http://127.0.0.1:${server.address().port}`;

let failures = 0;
const check = (ok, name, detail = '') => { console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}${detail !== '' ? '  (' + detail + ')' : ''}`); if (!ok) failures++; };
const { cdp, close } = await launch(chromePath, ext);
await cdp.send('Page.enable');

const state = (id) => cdp.eval(`(() => { const i = document.getElementById('${id}'); return i ? { level: i.getAttribute('data-pi17'), filter: getComputedStyle(i).filter, content: getComputedStyle(i).content, src: i.dataset.pi17src || '' } : null })()`);
async function waitLevel(id, want, ms = 30000) {
  let s;
  for (let t = 0; t < ms; t += 250) { s = await state(id); if (s && s.level === want) return s; await sleep(250); }
  return s;
}

try {
  // Find the extension id from the blocked page (works offline).
  const blockedUrl = await cdp.open('https://www.pornhub.com/');
  const id = blockedUrl.startsWith('chrome-extension://') ? new URL(blockedUrl).host : null;
  check(!!id, 'extension loaded', blockedUrl);
  const extPage = `chrome-extension://${id}/popup.html`;
  const setStorage = async (obj) => { await cdp.open(extPage, 500); await cdp.eval(`chrome.storage.local.set(${JSON.stringify(obj)})`); };

  // Model sanity through the real message path (popup → background → model).
  await cdp.open(extPage, 500);
  const r = await cdp.eval(`chrome.runtime.sendMessage({ type: 'classify', url: '${origin}/sky.png' })`);
  const stub = !!(r && r.stub);
  console.log(`mode: ${stub ? 'STUB classifier (plumbing only)' : 'real model'}  answer: ${JSON.stringify(r)}`);
  check(r && !r.error && Array.isArray(r.probs) && r.probs.length === 5, 'model answers with 5 probabilities');
  if (r && r.probs) check(Math.abs(r.probs.reduce((a, b) => a + b, 0) - 1) < 0.02, 'probabilities sum to 1');
  const times = [];
  for (const n of ['paper.png', 'grass.png', 'later.png']) {
    const x = await cdp.eval(`chrome.runtime.sendMessage({ type: 'classify', url: '${origin}/${n}' })`);
    times.push(x.ms);
    console.log(`  ${n}: level=${x.level} explicit=${x.scores?.explicit?.toFixed(3)} suggestive=${x.scores?.suggestive?.toFixed(3)} ms=${x.ms}`);
  }
  console.log(`  time per image (first run includes model load): ${times.join(', ')} ms`);

  // 1. Normal page: safe images are revealed, tiny images are skipped, a slow image stays blurred until checked.
  await cdp.send('Page.navigate', { url: `${origin}/page.html` });
  await sleep(1200);
  const slowEarly = await state('slow');
  check(slowEarly && !slowEarly.level && /blur/.test(slowEarly.filter), 'image not yet checked is blurred', JSON.stringify(slowEarly));
  for (const n of ['sky', 'paper', 'grass']) {
    const s = await waitLevel(n, 'ALLOW');
    check(s && s.level === 'ALLOW' && s.filter === 'none', `safe image "${n}" is shown`, JSON.stringify(s));
  }
  const tiny = await waitLevel('tiny', 'ALLOW', 5000);
  check(tiny && tiny.level === 'ALLOW', 'tiny image (icon size) is not held back');
  const slow = await waitLevel('slow', 'ALLOW', 20000);
  check(slow && slow.level === 'ALLOW', 'slow image is shown once checked');
  if (stub) {
    const red = await waitLevel('red', 'BLOCK');
    check(red && red.level === 'BLOCK' && /blocked-image\.svg/.test(red.content), 'stub "explicit" image is replaced by the blocked tile', JSON.stringify(red));
    const orange = await waitLevel('orange', 'BLUR');
    check(orange && orange.level === 'BLUR' && /blur/.test(orange.filter), 'stub "suggestive" image stays blurred', JSON.stringify(orange));
  }

  // 2. A picture that changes its address (lazy loading) is checked again.
  await cdp.eval(`document.getElementById('sky').src = '${origin}/later.png'`);
  await sleep(150);
  const changed = await state('sky');
  check(changed && changed.level !== 'BLOCK', 'new address is re-checked', JSON.stringify(changed));
  const later = await waitLevel('sky', 'ALLOW');
  check(later && later.level === 'ALLOW' && later.src.endsWith('later.png'), 'changed image is checked and shown', JSON.stringify(later));

  // 3. The blur and block paths with the real model, using the test-only forced level (unpacked installs only).
  for (const want of ['BLUR', 'BLOCK']) {
    await setStorage({ testForceLevel: want });
    await cdp.open(`${origin}/page.html?${want}`, 500);
    const s = await waitLevel('paper', want);
    const ok = want === 'BLUR' ? /blur\(28px\)/.test(s?.filter || '') : /blocked-image\.svg/.test(s?.content || '');
    check(s && s.level === want && ok, `${want} decision is applied to the page`, JSON.stringify(s));
  }
  await setStorage({ testForceLevel: null });

  // 4. Counters (numbers only).
  await cdp.open(extPage, 800);
  const counts = await cdp.eval(`chrome.storage.local.get({ imagesBlocked: 0, imagesBlurred: 0 })`);
  check(counts.imagesBlocked > 0 && counts.imagesBlurred > 0, 'blocked and blurred images are counted', JSON.stringify(counts));

  // 5. Switched off: nothing is blurred or checked.
  await setStorage({ imageAI: false });
  await cdp.open(`${origin}/page.html?off`, 2500);
  const off = await state('paper');
  const htmlOff = await cdp.eval(`document.documentElement.hasAttribute('data-pi17-off')`);
  check(htmlOff && off && off.filter === 'none', 'switched off: images are not blurred', JSON.stringify(off));
  await setStorage({ imageAI: true });
} catch (e) {
  check(false, 'run', e.stack || e.message);
} finally {
  await close();
  server.close();
}
console.log(failures === 0 ? 'IMAGE E2E OK' : `IMAGE E2E FAILED (${failures})`);
process.exit(failures === 0 ? 0 : 1);
