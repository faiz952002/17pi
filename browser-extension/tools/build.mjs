// Builds the 17π extension for Chrome/Edge and Firefox into dist/. No dependencies.
// The block list is the same seed list the Android and Windows apps use.
import { readFileSync, writeFileSync, mkdirSync, rmSync, copyFileSync, existsSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { deflateSync } from 'node:zlib';
import { execFileSync } from 'node:child_process';
import { parseList, blockRules, safeSearchRules, validate } from '../src/lib/rules.js';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const src = join(root, 'src');
const seed = join(root, '..', 'app', 'src', 'main', 'assets', 'blocklists', 'seed.txt');
const PAGES = ['blocked.html', 'blocked.js', 'popup.html', 'popup.js', 'style.css'];

const domains = parseList(readFileSync(seed, 'utf8'));
if (domains.length < 10) throw new Error(`seed list too small (${domains.length})`);
const block = validate(blockRules(domains));
const safe = validate(safeSearchRules());
const base = JSON.parse(readFileSync(join(src, 'manifest.base.json'), 'utf8'));

const targets = {
  chrome: base,
  firefox: {
    ...base,
    browser_specific_settings: {
      gecko: {
        id: '17pi-extension@seventeenpi',
        strict_min_version: '128.0',
        data_collection_permissions: { required: ['none'] },
      },
    },
  },
};

for (const [name, manifest] of Object.entries(targets)) {
  const out = join(root, 'dist', name);
  rmSync(out, { recursive: true, force: true });
  mkdirSync(join(out, 'rules'), { recursive: true });
  mkdirSync(join(out, 'icons'), { recursive: true });
  writeFileSync(join(out, 'manifest.json'), JSON.stringify(manifest, null, 2));
  writeFileSync(join(out, 'rules', 'block.json'), JSON.stringify(block, null, 1));
  writeFileSync(join(out, 'rules', 'safesearch.json'), JSON.stringify(safe, null, 1));
  for (const f of PAGES) copyFileSync(join(src, f), join(out, f));
  for (const size of [16, 48, 128]) writeFileSync(join(out, 'icons', `icon${size}.png`), icon(size));
  const zip = join(root, 'dist', `17pi-extension-${name}-${manifest.version}.zip`);
  rmSync(zip, { force: true });
  if (existsSync('/usr/bin/zip') || process.platform !== 'win32') {
    try { execFileSync('zip', ['-qr', zip, '.'], { cwd: out }); } catch { console.warn('zip not available; skipped', zip); }
  }
  console.log(`${name}: ${domains.length} blocked domains, ${block.length + safe.length} rules -> dist/${name}`);
}

/** A green circle with a white ring: the 17π mark, drawn without any image library. */
function icon(size) {
  const px = Buffer.alloc(size * size * 4);
  const c = (size - 1) / 2;
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      const d = Math.hypot(x - c, y - c) / (size / 2);
      const i = (y * size + x) * 4;
      if (d > 1) continue; // transparent
      const ring = d > 0.52 && d < 0.68;
      px[i] = ring ? 255 : 0x1b; px[i + 1] = ring ? 255 : 0x7f; px[i + 2] = ring ? 255 : 0x4c;
      px[i + 3] = Math.round(255 * Math.min(1, (1 - d) * size / 2)); // soft edge
    }
  }
  const raw = Buffer.alloc(size * (size * 4 + 1));
  for (let y = 0; y < size; y++) px.copy(raw, y * (size * 4 + 1) + 1, y * size * 4, (y + 1) * size * 4);
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(size, 0); ihdr.writeUInt32BE(size, 4); ihdr[8] = 8; ihdr[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}

function chunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
  const body = Buffer.concat([Buffer.from(type), data]);
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(body));
  return Buffer.concat([len, body, crc]);
}

function crc32(buf) {
  let c = ~0;
  for (const b of buf) { c ^= b; for (let k = 0; k < 8; k++) c = (c >>> 1) ^ (0xedb88320 & -(c & 1)); }
  return ~c >>> 0;
}
