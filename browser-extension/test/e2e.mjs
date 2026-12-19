// End-to-end test: loads the built extension (dist/chrome) into a real Chrome and checks what the
// browser actually does. No dependencies: talks to Chrome over the DevTools protocol.
// Usage: node test/e2e.mjs [path-to-chrome]   (Chrome for Testing or Chromium; branded Chrome ignores --load-extension)
import { spawn } from 'node:child_process';
import { mkdtempSync, readFileSync, existsSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';

const chromePath = process.argv[2] || process.env.CHROME_PATH || 'google-chrome';
const ext = resolve(new URL('../dist/chrome', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1'));
if (!existsSync(join(ext, 'manifest.json'))) throw new Error('build first: node tools/build.mjs');
const profile = mkdtempSync(join(tmpdir(), '17pi-ext-'));
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

const chrome = spawn(chromePath, [
  '--headless=new', '--no-first-run', '--no-default-browser-check', '--disable-gpu',
  ...(process.platform === 'linux' && (process.getuid?.() === 0 || process.env.CI) ? ['--no-sandbox'] : []),
  `--user-data-dir=${profile}`, `--disable-extensions-except=${ext}`, `--load-extension=${ext}`,
  '--remote-debugging-port=0', 'about:blank',
], { stdio: 'ignore' });

let failures = 0;
const check = (ok, name, detail = '') => {
  console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}${detail ? '  (' + detail + ')' : ''}`);
  if (!ok) failures++;
};

try {
  // Chrome writes the port it picked into DevToolsActivePort.
  let port;
  for (let i = 0; i < 100 && !port; i++) {
    const f = join(profile, 'DevToolsActivePort');
    if (existsSync(f)) port = readFileSync(f, 'utf8').split('\n')[0].trim();
    else await sleep(100);
  }
  if (!port) throw new Error('Chrome did not start');
  const base = `http://127.0.0.1:${port}`;

  let extId; // taken from the blocked page's address (other built-in extensions also show up as targets)

  const page = await (await fetch(`${base}/json/new?about:blank`, { method: 'PUT' })).json();
  const cdp = await connect(page.webSocketDebuggerUrl);
  await cdp.send('Page.enable');
  await cdp.send('Network.enable');
  const requests = [];
  const extraHeaders = [];
  cdp.on('Network.requestWillBeSent', (p) => requests.push(p.request.url));
  cdp.on('Network.requestWillBeSentExtraInfo', (p) => extraHeaders.push(p.headers));

  async function open(url, waitMs = 2500) {
    await cdp.send('Page.navigate', { url });
    await sleep(waitMs);
    return (await cdp.send('Runtime.evaluate', { expression: 'location.href', returnByValue: true })).result.value;
  }

  // 1. Explicit site → 17π blocked page.
  let url = await open('https://www.pornhub.com/');
  check(url.startsWith('chrome-extension://') && url.endsWith('/blocked.html'), 'explicit site shows the 17pi blocked page', url);
  if (url.startsWith('chrome-extension://')) extId = new URL(url).host;

  // 2. Subdomain of a listed domain.
  url = await open('https://de.xvideos.com/some/page');
  check(url.endsWith('/blocked.html'), 'subdomain of a listed domain is blocked', url);

  // 3. Normal site is not touched (it may fail to load offline; it must not be redirected).
  url = await open('https://www.wikipedia.org/');
  check(!url.startsWith('chrome-extension://'), 'normal site is not blocked', url);

  // 4. Google Search gets safe=active, without a redirect loop.
  requests.length = 0;
  await open('https://www.google.com/search?q=weather', 4000);
  const g = requests.filter((u) => /^https:\/\/www\.google\.com\/search\?/.test(u));
  check(g.some((u) => /[?&]safe=active(&|$)/.test(u)), 'Google search request carries safe=active', g.join(' | '));
  check(g.length <= 3, 'no redirect loop on Google search', `${g.length} requests`);

  // 5. Bing and DuckDuckGo.
  requests.length = 0;
  await open('https://www.bing.com/search?q=weather', 3000);
  check(requests.some((u) => u.startsWith('https://www.bing.com/search?') && /[?&]adlt=strict/.test(u)), 'Bing search carries adlt=strict');
  requests.length = 0;
  await open('https://duckduckgo.com/?q=weather', 3000);
  check(requests.some((u) => u.startsWith('https://duckduckgo.com/?') && /[?&]kp=1/.test(u)), 'DuckDuckGo carries kp=1');

  // 6. YouTube requests carry the Restricted Mode header.
  extraHeaders.length = 0;
  await open('https://www.youtube.com/', 3000);
  if (process.env.E2E_OFFLINE && extraHeaders.length === 0) {
    console.log('SKIP  YouTube header on the wire (no network here; checked in CI)');
  } else {
    check(extraHeaders.some((h) => Object.entries(h).some(([k, v]) => k.toLowerCase() === 'youtube-restrict' && v === 'Strict')), 'YouTube request has YouTube-Restrict: Strict',
      `${extraHeaders.length} header sets seen`);
  }

  // 7. Popup shows protection on and counts the blocked pages (numbers only).
  if (extId) {
    url = await open(`chrome-extension://${extId}/popup.html`, 1500);
    const text = (await cdp.send('Runtime.evaluate', { expression: 'document.body.innerText', returnByValue: true })).result.value;
    check(/Protection on/.test(text), 'popup shows protection on');
    const count = (await cdp.send('Runtime.evaluate', { expression: 'document.getElementById("count").textContent', returnByValue: true })).result.value;
    check(Number(count) >= 2, 'blocked pages are counted', `count=${count}`);

    // YouTube header decided by Chrome itself, independent of the network (unpacked extensions only).
    const yt = (await cdp.send('Runtime.evaluate', {
      expression: `chrome.declarativeNetRequest.testMatchOutcome({url:'https://www.youtube.com/watch?v=x', type:'main_frame'}).then(r => JSON.stringify(r)).catch(e => 'error: ' + e.message)`,
      awaitPromise: true, returnByValue: true,
    })).result.value;
    check(/"rulesetId":"safesearch"/.test(yt) && /"ruleId":103/.test(yt), 'Chrome matches the YouTube Restricted Mode rule', yt);

    // 8. Switching off really disables the rules, switching on restores them.
    await cdp.send('Runtime.evaluate', { expression: 'chrome.declarativeNetRequest.updateEnabledRulesets({disableRulesetIds:["block","safesearch"]})', awaitPromise: true });
    url = await open('https://www.pornhub.com/');
    check(!url.endsWith('/blocked.html'), 'switched off: site is no longer blocked', url);
    await open(`chrome-extension://${extId}/popup.html`, 1000);
    await cdp.send('Runtime.evaluate', { expression: 'chrome.declarativeNetRequest.updateEnabledRulesets({enableRulesetIds:["block","safesearch"]})', awaitPromise: true });
    url = await open('https://www.pornhub.com/');
    check(url.endsWith('/blocked.html'), 'switched on again: blocked again', url);
  } else {
    check(false, 'extension id found');
  }
  cdp.close();
} catch (e) {
  check(false, 'e2e run', e.message);
} finally {
  chrome.kill();
  await sleep(300);
  rmSync(profile, { recursive: true, force: true, maxRetries: 3 });
}
console.log(failures === 0 ? 'EXTENSION E2E OK' : `EXTENSION E2E FAILED (${failures})`);
process.exit(failures === 0 ? 0 : 1);

function connect(wsUrl) {
  const ws = new WebSocket(wsUrl);
  let id = 0;
  const pending = new Map();
  const listeners = new Map();
  ws.onmessage = (m) => {
    const msg = JSON.parse(m.data);
    if (msg.id && pending.has(msg.id)) {
      const { resolve: ok, reject } = pending.get(msg.id);
      pending.delete(msg.id);
      msg.error ? reject(new Error(msg.error.message)) : ok(msg.result);
    } else if (msg.method) (listeners.get(msg.method) || []).forEach((f) => f(msg.params));
  };
  return new Promise((ready, fail) => {
    ws.onerror = () => fail(new Error('DevTools connection failed'));
    ws.onopen = () => ready({
      send: (method, params = {}) => new Promise((ok, reject) => {
        const n = ++id;
        pending.set(n, { resolve: ok, reject });
        ws.send(JSON.stringify({ id: n, method, params }));
      }),
      on: (method, f) => listeners.set(method, [...(listeners.get(method) || []), f]),
      close: () => ws.close(),
    });
  });
}
