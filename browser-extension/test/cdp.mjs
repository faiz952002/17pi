// Minimal Chrome DevTools Protocol helpers for the E2E tests (no dependencies).
import { spawn } from 'node:child_process';
import { mkdtempSync, readFileSync, existsSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

export const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

export async function launch(chromePath, extDir) {
  const profile = mkdtempSync(join(tmpdir(), '17pi-ext-'));
  const chrome = spawn(chromePath, [
    '--headless=new', '--no-first-run', '--no-default-browser-check', '--disable-gpu',
    ...(process.platform === 'linux' && (process.getuid?.() === 0 || process.env.CI) ? ['--no-sandbox'] : []),
    `--user-data-dir=${profile}`, `--disable-extensions-except=${extDir}`, `--load-extension=${extDir}`,
    '--remote-debugging-port=0', 'about:blank',
  ], { stdio: 'ignore' });
  let port;
  for (let i = 0; i < 100 && !port; i++) {
    const f = join(profile, 'DevToolsActivePort');
    if (existsSync(f)) port = readFileSync(f, 'utf8').split('\n')[0].trim();
    else await sleep(100);
  }
  if (!port) throw new Error('Chrome did not start');
  const base = `http://127.0.0.1:${port}`;
  const page = await (await fetch(`${base}/json/new?about:blank`, { method: 'PUT' })).json();
  const cdp = await connect(page.webSocketDebuggerUrl);
  return {
    cdp,
    async close() { cdp.close(); chrome.kill(); await sleep(300); rmSync(profile, { recursive: true, force: true, maxRetries: 3 }); },
  };
}

export function connect(wsUrl) {
  const ws = new WebSocket(wsUrl);
  let id = 0;
  const pending = new Map();
  const listeners = new Map();
  ws.onmessage = (m) => {
    const msg = JSON.parse(m.data);
    if (msg.id && pending.has(msg.id)) {
      const { ok, reject } = pending.get(msg.id);
      pending.delete(msg.id);
      msg.error ? reject(new Error(msg.error.message)) : ok(msg.result);
    } else if (msg.method) (listeners.get(msg.method) || []).forEach((f) => f(msg.params));
  };
  return new Promise((ready, fail) => {
    ws.onerror = () => fail(new Error('DevTools connection failed'));
    ws.onopen = () => {
      const api = {
        send: (method, params = {}) => new Promise((ok, reject) => { const n = ++id; pending.set(n, { ok, reject }); ws.send(JSON.stringify({ id: n, method, params })); }),
        on: (method, f) => listeners.set(method, [...(listeners.get(method) || []), f]),
        close: () => ws.close(),
        async eval(expression) {
          const r = await api.send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
          if (r.exceptionDetails) throw new Error(r.exceptionDetails.exception?.description || r.exceptionDetails.text);
          return r.result.value;
        },
        async open(url, waitMs = 1500) { await api.send('Page.navigate', { url }); await sleep(waitMs); return api.eval('location.href'); },
      };
      ready(api);
    };
  });
}

/** Tiny PNG encoder for synthetic test images (solid colours and gradients only). */
import { deflateSync } from 'node:zlib';
export function png(w, h, pixel) {
  const raw = Buffer.alloc(h * (w * 4 + 1));
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const [r, g, b, a = 255] = pixel(x, y);
    const i = y * (w * 4 + 1) + 1 + x * 4;
    raw[i] = r; raw[i + 1] = g; raw[i + 2] = b; raw[i + 3] = a;
  }
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  const chunk = (t, d) => { const l = Buffer.alloc(4); l.writeUInt32BE(d.length); const body = Buffer.concat([Buffer.from(t), d]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(body)); return Buffer.concat([l, body, c]); };
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}
function crc(buf) { let c = ~0; for (const b of buf) { c ^= b; for (let k = 0; k < 8; k++) c = (c >>> 1) ^ (0xedb88320 & -(c & 1)); } return ~c >>> 0; }
