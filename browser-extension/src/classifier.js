// Phase 3.2 — runs the 17π image model in the browser with ONNX Runtime Web (WebAssembly, CPU).
// Loaded in the Chrome offscreen document and in the Firefox background page.
// Images are fetched, scaled to 224 px in memory, classified and dropped. Nothing is stored or sent.
/* global ort, PiImage */
(function (root) {
  const SIZE = PiImage.SIZE;
  let sessionPromise = null;
  let inputName = null;
  // Decisions for this browser session only (memory, never written to disk). Never relaxed.
  const decisions = new Map();
  const MAX_REMEMBERED = 5000;

  function load() {
    if (!sessionPromise) {
      ort.env.wasm.wasmPaths = chrome.runtime.getURL('ort/');
      ort.env.wasm.numThreads = 1; // threads need cross-origin isolation; one thread is enough at 224 px
      sessionPromise = ort.InferenceSession.create(chrome.runtime.getURL('model/nsfw.onnx'), { executionProviders: ['wasm'] })
        .then((s) => { inputName = s.inputNames[0]; return s; })
        .catch((e) => { sessionPromise = null; throw e; });
    }
    return sessionPromise;
  }

  async function decode(blob) {
    try {
      return await createImageBitmap(blob);
    } catch (_) {
      // SVG and a few other formats: decode through an <img> (offscreen document / background page have a DOM).
      const url = URL.createObjectURL(blob);
      try {
        const img = new Image();
        img.src = url;
        await img.decode();
        return img;
      } finally {
        URL.revokeObjectURL(url);
      }
    }
  }

  async function pixels(url) {
    const res = await fetch(url, { credentials: 'include', cache: 'force-cache' });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const image = await decode(await res.blob());
    const canvas = typeof OffscreenCanvas !== 'undefined' ? new OffscreenCanvas(SIZE, SIZE) : Object.assign(document.createElement('canvas'), { width: SIZE, height: SIZE });
    const g = canvas.getContext('2d', { willReadFrequently: true });
    g.fillStyle = '#ffffff';
    g.fillRect(0, 0, SIZE, SIZE);
    g.imageSmoothingEnabled = true;
    g.imageSmoothingQuality = 'high';
    g.drawImage(image, 0, 0, SIZE, SIZE);
    if (image.close) image.close();
    return g.getImageData(0, 0, SIZE, SIZE).data;
  }

  /** → { level, scores, ms, cached } */
  async function classify(url, strict) {
    const key = (strict ? 's|' : 'n|') + url;
    if (decisions.has(key)) return { ...decisions.get(key), cached: true };
    const started = performance.now();
    const session = await load();
    const input = PiImage.toNhwc(await pixels(url));
    const tensor = new ort.Tensor('float32', input, [1, SIZE, SIZE, 3]);
    const out = await session.run({ [inputName]: tensor });
    const probs = Array.from(out[session.outputNames[0]].data);
    const scores = PiImage.scoresFromProbs(probs);
    const level = PiImage.decide(scores, strict);
    const result = { level, scores, probs, ms: Math.round(performance.now() - started) };
    if (decisions.size >= MAX_REMEMBERED) decisions.delete(decisions.keys().next().value);
    decisions.set(key, result);
    return { ...result, cached: false };
  }

  root.PiClassifier = { classify, load };
})(globalThis);
