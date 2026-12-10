# AI model

## How the model gets into the APK (automatic)
The **Prepare AI model** CI job downloads the GantMan/nsfw_model v1.1.0 release (MIT licence,
checked 2026-12-10; notice in `assets/models/LICENSE-nsfw_model.txt`), converts it to TFLite with
`tools/model/prepare_model.py` (dynamic-range quantised), verifies shape `[1,224,224,3] → [1,5]`
and that outputs are valid probabilities, and the build job bundles it into the APK. The converted
file is also uploaded as the `nsfw-model` artifact — copy it to `app/src/main/assets/models/` for
local Android Studio builds.

17π does **not** commit the model binary to Git. Until one is installed the app reports
"Model not installed" and does not classify anything (no invented results).

## Expected format
- File: `app/src/main/assets/models/nsfw.tflite` (kept uncompressed by Gradle)
- Config: `app/src/main/assets/models/model.json` — file path, label order, normalisation
- Input: `[1, H, W, 3]` float32 (or uint8), RGB
- Output: one probability per label

`ContentScores.fromFiveClass` maps labels to 17π scores:
`explicit = porn + hentai`, `suggestive = sexy`, `safe = neutral + drawings`.
A model with different labels needs a new mapping function in `core-engine` (plus tests).

## Suggested starting model
The open-source **GantMan/nsfw_model** (MobileNet v2, 224×224, 5 classes:
drawings, hentai, neutral, porn, sexy) matches this layout. At the time of writing it was
published under the MIT licence — **verify the licence yourself before shipping** and record it in
`docs/release/THIRD_PARTY.md`.

Conversion (on a machine with Python + TensorFlow; not needed on the phone):
```python
import tensorflow as tf
model = tf.keras.models.load_model("mobilenet_v2_140_224")   # downloaded SavedModel
conv = tf.lite.TFLiteConverter.from_keras_model(model)
conv.optimizations = [tf.lite.Optimize.DEFAULT]               # ~4× smaller, faster
open("nsfw.tflite", "wb").write(conv.convert())
```
Then set `"normalization": "zero_one"` (pixels / 255) in `model.json`.

## Calibration
Default thresholds (`ThresholdConfig`) are a starting point. Calibrate them with a properly
licensed evaluation set before release — see `docs/testing/CALIBRATION.md`.

## Rules
- Inference only on-device. No media is sent to any server.
- Never train or evaluate on illegal material. Any sexual imagery involving minors is illegal,
  must never be collected, and must be reported to the authorities if encountered.
