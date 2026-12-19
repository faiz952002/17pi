// Phase 3.2 — image decisions shared by the classifier, the content script and the tests.
// Same model, labels, preprocessing and thresholds as the Android and Windows apps.
// Classic script (no modules) so content scripts can use it; it defines globalThis.PiImage.
(function (root) {
  const LABELS = ['drawings', 'hentai', 'neutral', 'porn', 'sexy'];
  const SIZE = 224;
  /** Images smaller than this (icons, avatars, spacers) are not checked. */
  const MIN_SIDE = 48;
  const THRESHOLDS = {
    standard: { blockExplicit: 0.80, blurExplicit: 0.45, blurSuggestive: 0.70 },
    strict: { blockExplicit: 0.65, blurExplicit: 0.30, blurSuggestive: 0.55 },
  };
  const ORDER = { ALLOW: 0, BLUR: 1, BLOCK: 2 };

  /** Five model outputs → explicit / suggestive / safe, exactly like ContentScores.fromFiveClass. */
  function scoresFromProbs(probs) {
    if (!probs || probs.length !== LABELS.length) throw new Error(`model returned ${probs && probs.length} values`);
    const p = (name) => Math.min(1, Math.max(0, probs[LABELS.indexOf(name)]));
    return {
      explicit: Math.min(1, p('porn') + p('hentai')),
      suggestive: p('sexy'),
      safe: Math.min(1, p('neutral') + p('drawings')),
    };
  }

  function decide(scores, strict) {
    const t = strict ? THRESHOLDS.strict : THRESHOLDS.standard;
    if (scores.explicit >= t.blockExplicit) return 'BLOCK';
    if (scores.explicit >= t.blurExplicit) return 'BLUR';
    if (scores.suggestive >= t.blurSuggestive) return 'BLUR';
    return 'ALLOW';
  }

  /** Never relaxes: once blurred or blocked, an image stays at least that strict. */
  function stricter(a, b) {
    if (!(a in ORDER)) return b;
    if (!(b in ORDER)) return a;
    return ORDER[a] >= ORDER[b] ? a : b;
  }

  function shouldCheck(width, height) {
    return width >= MIN_SIDE && height >= MIN_SIDE;
  }

  /** Only images the extension can fetch itself are checked. */
  function checkableUrl(url) {
    return typeof url === 'string' && /^(https?:|data:image\/)/i.test(url);
  }

  /**
   * RGBA pixels (SIZE×SIZE, already scaled) → NHWC float input in 0..1.
   * Transparent pixels are placed on white, as the user sees them.
   */
  function toNhwc(rgba, size = SIZE) {
    if (rgba.length !== size * size * 4) throw new Error('pixel buffer has the wrong size');
    const out = new Float32Array(size * size * 3);
    for (let i = 0, o = 0; i < rgba.length; i += 4) {
      const a = rgba[i + 3] / 255;
      out[o++] = (rgba[i] * a + 255 * (1 - a)) / 255;
      out[o++] = (rgba[i + 1] * a + 255 * (1 - a)) / 255;
      out[o++] = (rgba[i + 2] * a + 255 * (1 - a)) / 255;
    }
    return out;
  }

  const api = { LABELS, SIZE, MIN_SIDE, THRESHOLDS, scoresFromProbs, decide, stricter, shouldCheck, checkableUrl, toNhwc };
  root.PiImage = api;
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
})(typeof globalThis !== 'undefined' ? globalThis : this);
