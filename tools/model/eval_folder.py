#!/usr/bin/env python3
"""
Measures 17π's image model on a folder of labelled pictures, the way Screen Guard and Media scan decide.

  NSFW_TFLITE=nsfw.tflite python tools/model/eval_folder.py <root> [--screen]

<root> holds one folder per true label: safe/, low/, medium/, high/ (any of them). "low" = revealing / suggestive,
"medium" = explicit but partly covered, "high" = clearly explicit. Pictures stay on this computer; nothing is uploaded.
The report gives, per true label, how the pictures were decided (ALLOW / BLUR / BLOCK), plus:
  - false blur rate: safe pictures that were blurred or blocked
  - missed rate: low/medium/high pictures that were allowed
  - precision and recall of "flagged" (BLUR or BLOCK) against "not safe", and the time per picture.
Only use pictures you are allowed to use; never commit them to the repository. The thresholds are the app's
(core-engine Classification.kt: ThresholdConfig, forScreen with --screen).
"""
import argparse, glob, os, sys, time
from PIL import Image, ImageOps

here = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, here)
try:  # the real runtime when installed (pip install ai-edge-litert), else the numpy one
    from ai_edge_litert.interpreter import Interpreter
    import numpy as np
    _it = Interpreter(model_path=os.environ.get('NSFW_TFLITE', 'nsfw.tflite')); _it.allocate_tensors()
    def classify(im):
        x = (np.asarray(im.convert('RGB').resize((224, 224), 2), np.float32) / 255.0)[None]
        _it.set_tensor(_it.get_input_details()[0]['index'], x); _it.invoke()
        p = _it.get_tensor(_it.get_output_details()[0]['index'])[0]
        return dict(zip(['drawings', 'hentai', 'neutral', 'porn', 'sexy'], map(float, p)))
except Exception:
    exec(open(os.path.join(here, 'tflite_numpy.py')).read())

BLOCK, BLUR_E, BLUR_S = 0.80, 0.45, 0.70   # ThresholdConfig defaults (Sensitivity STANDARD)

def decide(p, screen):
    e = min(1.0, p['porn'] + p['hentai']); s = p['sexy']
    be, bs = (min(BLUR_E + 0.10, BLOCK - 0.01), min(BLUR_S + 0.15, 0.95)) if screen else (BLUR_E, BLUR_S)
    return 'BLOCK' if e >= BLOCK else 'BLUR' if e >= be or s >= bs else 'ALLOW'

def main():
    a = argparse.ArgumentParser(); a.add_argument('root'); a.add_argument('--screen', action='store_true'); o = a.parse_args()
    rows, t0, n = {}, time.time(), 0
    for label in ['safe', 'low', 'medium', 'high']:
        files = [f for f in glob.glob(os.path.join(o.root, label, '**', '*'), recursive=True) if f.lower().endswith(('.jpg', '.jpeg', '.png', '.webp'))]
        c = {'ALLOW': 0, 'BLUR': 0, 'BLOCK': 0}
        for f in files:
            try: c[decide(classify(ImageOps.exif_transpose(Image.open(f))), o.screen)] += 1; n += 1
            except Exception as e: print('skip', f, e, file=sys.stderr)
        if files: rows[label] = c
    print(f"{'label':8} {'n':>7} {'ALLOW':>7} {'BLUR':>7} {'BLOCK':>7}")
    for k, c in rows.items(): print(f"{k:8} {sum(c.values()):7d} {c['ALLOW']:7d} {c['BLUR']:7d} {c['BLOCK']:7d}")
    safe = rows.get('safe'); bad = [rows[k] for k in ('low', 'medium', 'high') if k in rows]
    tp = sum(c['BLUR'] + c['BLOCK'] for c in bad); fn = sum(c['ALLOW'] for c in bad); fp = (safe['BLUR'] + safe['BLOCK']) if safe else 0
    if safe: print(f"false blur rate (safe flagged): {fp / max(1, sum(safe.values())):.2%}")
    if bad: print(f"missed rate (not safe but allowed): {fn / max(1, tp + fn):.2%}")
    if safe and bad: print(f"precision {tp / max(1, tp + fp):.3f}  recall {tp / max(1, tp + fn):.3f}")
    print(f"{n} pictures, {(time.time() - t0) / max(1, n) * 1000:.0f} ms each on this computer ({'screen' if o.screen else 'media'} thresholds)")

if __name__ == '__main__': main()
