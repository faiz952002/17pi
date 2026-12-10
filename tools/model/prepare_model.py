#!/usr/bin/env python3
"""
Converts the open-source GantMan/nsfw_model (MIT) MobileNet v2 224x224 classifier to
TensorFlow Lite for 17π, then verifies the result before it is bundled in the APK.

Usage:
  python prepare_model.py --src <folder with the extracted release files> --out nsfw.tflite

The source files come from https://github.com/GantMan/nsfw_model/releases/tag/1.1.0
(CI downloads them with `gh release download`). Nothing here trains or evaluates on images.
"""
import argparse
import hashlib
import os
import sys

import numpy as np
import tensorflow as tf

LABELS = ["drawings", "hentai", "neutral", "porn", "sexy"]
SIZE = 224


def find_saved_model(root):
    for d, _, files in os.walk(root):
        if "saved_model.pb" in files and "224" in d:
            return d
    for d, _, files in os.walk(root):
        if "saved_model.pb" in files:
            return d
    return None


def find_h5(root):
    for d, _, files in os.walk(root):
        for f in files:
            if f.endswith(".h5") and "224" in f:
                return os.path.join(d, f)
    return None


def fp16(conv):
    """
    Float16 weights: half the size of float32 and nearly identical outputs.
    (Int8 dynamic-range quantisation was tried first and shifted probabilities by up to 0.10,
    which is enough to flip decisions near the thresholds — caught by export_onnx.py.)
    """
    conv.optimizations = [tf.lite.Optimize.DEFAULT]
    conv.target_spec.supported_types = [tf.float16]


def convert(src):
    saved = find_saved_model(src)
    errors = []
    if saved:
        print(f"Converting SavedModel: {saved}")
        try:
            conv = tf.lite.TFLiteConverter.from_saved_model(saved)
            fp16(conv)
            return conv.convert()
        except Exception as e:  # fall through to Keras loading
            errors.append(f"from_saved_model: {e}")
    h5 = find_h5(src)
    candidates = [p for p in [saved, h5] if p]
    for path in candidates:
        try:
            import tensorflow_hub as hub
            print(f"Loading with Keras: {path}")
            model = tf.keras.models.load_model(path, custom_objects={"KerasLayer": hub.KerasLayer}, compile=False)
            conv = tf.lite.TFLiteConverter.from_keras_model(model)
            fp16(conv)
            return conv.convert()
        except Exception as e:
            errors.append(f"keras {path}: {e}")
    sys.exit("Conversion failed:\n" + "\n".join(errors) + f"\nFiles under {src}:\n" +
             "\n".join(os.path.join(d, f) for d, _, fs in os.walk(src) for f in fs))


def verify(tflite_bytes):
    interp = tf.lite.Interpreter(model_content=tflite_bytes)
    interp.allocate_tensors()
    inp = interp.get_input_details()[0]
    out = interp.get_output_details()[0]
    print("input", inp["shape"], inp["dtype"].__name__, "output", out["shape"], out["dtype"].__name__)
    assert list(inp["shape"]) == [1, SIZE, SIZE, 3], f"unexpected input shape {inp['shape']}"
    assert inp["dtype"] == np.float32, "expected float32 input"
    assert out["shape"][-1] == len(LABELS), f"expected {len(LABELS)} outputs"

    rng = np.random.default_rng(17)
    probes = {
        "mid-grey": np.full((1, SIZE, SIZE, 3), 0.5, np.float32),
        "noise": rng.random((1, SIZE, SIZE, 3), dtype=np.float32),
        "white": np.ones((1, SIZE, SIZE, 3), np.float32),
    }
    for name, x in probes.items():
        interp.set_tensor(inp["index"], x)
        interp.invoke()
        p = interp.get_tensor(out["index"])[0]
        assert np.all(np.isfinite(p)), f"{name}: non-finite output"
        assert abs(float(p.sum()) - 1.0) < 1e-3, f"{name}: outputs do not sum to 1 ({p.sum()})"
        print(f"  probe {name:9s} " + " ".join(f"{l}={v:.3f}" for l, v in zip(LABELS, p)))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", required=True)
    ap.add_argument("--out", required=True)
    a = ap.parse_args()
    data = convert(a.src)
    verify(data)
    with open(a.out, "wb") as f:
        f.write(data)
    print(f"Wrote {a.out}: {len(data) / 1e6:.2f} MB, sha256 {hashlib.sha256(data).hexdigest()}")


if __name__ == "__main__":
    main()
