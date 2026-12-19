// TEST DOUBLE — only built with PI17_STUB_AI=1 (local plumbing tests where ONNX Runtime is not available).
// Decides by the average colour of synthetic test images: red → explicit, orange → suggestive, else neutral.
// Never shipped: the release build fails without the real model and runtime.
(function (root) {
  async function classify(url, strict) {
    const t = performance.now();
    const res = await fetch(url);
    const bmp = await createImageBitmap(await res.blob());
    const c = new OffscreenCanvas(16, 16); const g = c.getContext('2d');
    g.drawImage(bmp, 0, 0, 16, 16);
    const d = g.getImageData(0, 0, 16, 16).data;
    let r = 0, gr = 0, b = 0;
    for (let i = 0; i < d.length; i += 4) { r += d[i]; gr += d[i + 1]; b += d[i + 2]; }
    const n = d.length / 4; r /= n; gr /= n; b /= n;
    // drawings, hentai, neutral, porn, sexy
    const probs = r > 200 && gr < 60 ? [0, 0, 0.05, 0.95, 0] : r > 200 && gr > 100 && gr < 200 && b < 80 ? [0, 0, 0.1, 0, 0.9] : [0.1, 0, 0.9, 0, 0];
    const scores = PiImage.scoresFromProbs(probs);
    return { level: PiImage.decide(scores, strict), scores, probs, ms: Math.round(performance.now() - t), cached: false, stub: true };
  }
  root.PiClassifier = { classify, load: async () => {} };
})(globalThis);
