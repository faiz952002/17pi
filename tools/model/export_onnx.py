#!/usr/bin/env python3
"""
Exports the same nsfw_model (MIT) SavedModel to ONNX for the desktop apps (Windows/macOS),
verifies it with ONNX Runtime, and checks that it agrees with the Android TFLite model.

Usage:
  python export_onnx.py --src <extracted release folder> --tflite nsfw.tflite --out nsfw.onnx
"""
import argparse
import hashlib
import os
import subprocess
import sys

import numpy as np

SIZE = 224
LABELS = ["drawings", "hentai", "neutral", "porn", "sexy"]


def find_saved_model(root):
    hits = [d for d, _, f in os.walk(root) if "saved_model.pb" in f]
    hits.sort(key=lambda d: "224" not in d)
    return hits[0] if hits else None


def probes():
    rng = np.random.default_rng(17)
    g = np.linspace(0, 1, SIZE, dtype=np.float32)
    grad = np.stack(np.meshgrid(g, g) + [np.full((SIZE, SIZE), 0.5, np.float32)], -1)[None]
    return {
        "mid-grey": np.full((1, SIZE, SIZE, 3), 0.5, np.float32),
        "noise": rng.random((1, SIZE, SIZE, 3), dtype=np.float32),
        "white": np.ones((1, SIZE, SIZE, 3), np.float32),
        "gradient": grad.astype(np.float32),
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", required=True)
    ap.add_argument("--tflite", required=True)
    ap.add_argument("--out", required=True)
    a = ap.parse_args()

    saved = find_saved_model(a.src)
    if not saved:
        sys.exit(f"No SavedModel found under {a.src}")
    subprocess.check_call([sys.executable, "-m", "tf2onnx.convert", "--saved-model", saved,
                           "--output", a.out, "--opset", "13"])

    import onnxruntime as ort
    import tensorflow as tf

    sess = ort.InferenceSession(a.out, providers=["CPUExecutionProvider"])
    inp, out = sess.get_inputs()[0], sess.get_outputs()[0]
    print("ONNX input", inp.name, inp.shape, inp.type, "output", out.name, out.shape)
    assert inp.shape[1:] == [SIZE, SIZE, 3], f"expected NHWC 224x224x3, got {inp.shape}"
    assert out.shape[-1] == len(LABELS)

    tfl = tf.lite.Interpreter(model_path=a.tflite)
    tfl.allocate_tensors()
    ti, to = tfl.get_input_details()[0], tfl.get_output_details()[0]

    worst = 0.0
    for name, x in probes().items():
        p = sess.run([out.name], {inp.name: x})[0][0]
        assert np.all(np.isfinite(p)) and abs(float(p.sum()) - 1) < 1e-3, f"{name}: bad probabilities {p}"
        tfl.set_tensor(ti["index"], x)
        tfl.invoke()
        q = tfl.get_tensor(to["index"])[0]
        diff = float(np.max(np.abs(p - q)))
        worst = max(worst, diff)
        print(f"  {name:9s} onnx " + " ".join(f"{v:.3f}" for v in p) + f" | max diff vs tflite {diff:.4f}")
    # Android (float16 TFLite) and desktop (float32 ONNX) must make the same decisions:
    # allow only tiny numeric differences.
    assert worst < 0.03, f"ONNX and TFLite disagree too much (max diff {worst:.3f})"

    data = open(a.out, "rb").read()
    print(f"Wrote {a.out}: {len(data) / 1e6:.2f} MB, sha256 {hashlib.sha256(data).hexdigest()}, max diff vs TFLite {worst:.4f}")


if __name__ == "__main__":
    main()
