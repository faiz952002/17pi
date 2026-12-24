// Builds the 17π extension for Chrome/Edge and Firefox into dist/. No dependencies.
// The block list is the same seed list the Android and Windows apps use.
import { readFileSync, writeFileSync, mkdirSync, rmSync, copyFileSync, existsSync, readdirSync, statSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { deflateSync } from 'node:zlib';
import { execFileSync } from 'node:child_process';
import { parseList, blockRules, safeSearchRules, validate } from '../src/lib/rules.js';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const src = join(root, 'src');
const seed = join(root, '..', 'app', 'src', 'main', 'assets', 'blocklists', 'seed.txt');
const PAGES = ['blocked.html', 'blocked.js', 'popup.html', 'popup.js', 'style.css', 'content.js', 'background.js',
  'offscreen.html', 'offscreen.js', 'lib/imagepolicy.js', 'icons/blocked-image.svg'];

// Phase 3.2: the image model and ONNX Runtime Web. Required for a real build.
const stub = process.env.PI17_STUB_AI === '1';
const modelFile = process.env.PI17_MODEL || join(root, '..', 'desktop-app', 'resources', 'common', 'models', 'nsfw.onnx');
const ortDist = process.env.PI17_ORT_DIST || join(root, 'node_modules', 'onnxruntime-web', 'dist');
const ORT_FILES = ['ort.wasm.min.js', 'ort-wasm-simd-threaded.wasm', 'ort-wasm-simd-threaded.mjs'];
if (!stub) {
  if (!existsSync(modelFile)) throw new Error(`model not found: ${modelFile} (set PI17_MODEL)`);
  const missing = ORT_FILES.filter((f) => !existsSync(join(ortDist, f)));
  if (missing.length) {
    const have = existsSync(ortDist) ? readdirSync(ortDist).join(', ') : 'no dist folder';
    throw new Error(`ONNX Runtime Web files missing: ${missing.join(', ')} in ${ortDist} (have: ${have}). Run: npm install --no-save onnxruntime-web@1.20.1`);
  }
} else {
  console.warn('*** PI17_STUB_AI=1: test build with a FAKE classifier. Never publish this build. ***');
}

const domains = parseList(readFileSync(seed, 'utf8'));
if (domains.length < 10) throw new Error(`seed list too small (${domains.length})`);
const block = validate(blockRules(domains));
const safe = validate(safeSearchRules());
const base = JSON.parse(readFileSync(join(src, 'manifest.base.json'), 'utf8'));

const targets = {
  chrome: { ...base, permissions: [...base.permissions, 'offscreen'], background: { service_worker: 'background.js' } },
  firefox: {
    ...base,
    background: { scripts: ['ort/ort.wasm.min.js', 'lib/imagepolicy.js', 'classifier.js', 'background.js'] },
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
  mkdirSync(join(out, 'lib'), { recursive: true });
  mkdirSync(join(out, 'ort'), { recursive: true });
  mkdirSync(join(out, 'model'), { recursive: true });
  for (const f of PAGES) copyFileSync(join(src, f), join(out, f));
  if (stub) {
    copyFileSync(join(root, 'tools', 'stub-classifier.js'), join(out, 'classifier.js'));
    writeFileSync(join(out, 'ort', 'ort.wasm.min.js'), '// stub build: no ONNX Runtime\n');
  } else {
    copyFileSync(join(src, 'classifier.js'), join(out, 'classifier.js'));
    for (const f of ORT_FILES) copyFileSync(join(ortDist, f), join(out, 'ort', f));
    copyFileSync(modelFile, join(out, 'model', 'nsfw.onnx'));
  }
  // The 17π logo (src/icons/icon*.png).
  for (const size of [16, 32, 48, 128]) copyFileSync(join(src, 'icons', `icon${size}.png`), join(out, 'icons', `icon${size}.png`));
  const zip = join(root, 'dist', `17pi-extension-${name}-${manifest.version}.zip`);
  rmSync(zip, { force: true });
  if (existsSync('/usr/bin/zip') || process.platform !== 'win32') {
    try { execFileSync('zip', ['-qr', zip, '.'], { cwd: out }); } catch { console.warn('zip not available; skipped', zip); }
  }
  const mb = (dirSize(out) / 1048576).toFixed(1);
  console.log(`${name}: ${domains.length} blocked domains, ${block.length + safe.length} rules, ${stub ? 'STUB AI' : 'AI model + ONNX Runtime'}, ${mb} MB -> dist/${name}`);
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

function dirSize(d) {
  let n = 0;
  for (const f of readdirSync(d)) { const p = join(d, f); const st = statSync(p); n += st.isDirectory() ? dirSize(p) : st.size; }
  return n;
}
