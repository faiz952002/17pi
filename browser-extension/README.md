# 17π browser extension (Phase 3.1 + 3.2)

Blocks explicit websites and keeps Safe Search on, inside the browser. It closes a gap the DNS
filter cannot: browsers that use their own encrypted DNS (DNS-over-HTTPS).

## What it does
- Explicit websites (same list as the Android and Windows apps, all subdomains) → "Blocked by 17π" page;
  images, video and scripts from those domains are cancelled.
- Safe Search: Google `safe=active`, Bing `adlt=strict`, DuckDuckGo `kp=1`, YouTube Restricted Mode header.
- Images (3.2): every image of 48 px or more stays blurred until the 17π model has checked it on this device.
  Safe → shown; suggestive → stays blurred; explicit → replaced by an "Image blocked by 17π" tile.
  Same model, labels, preprocessing and thresholds as the apps (ONNX Runtime Web, WebAssembly, about 50 ms per image).
- Popup: status, counts, website protection off/on, image checking off/on, strict mode.

## Privacy
Website rules are `declarativeNetRequest` rules the browser applies itself. The image check reads image
addresses only, fetches each image inside the extension, scales it to 224 px in memory and drops it.
Decisions are kept in memory for the browser session; nothing is written to disk or sent anywhere.
Stored values: counts and the two on/off settings.
`<all_urls>` host access is required so redirects work whichever site links to a blocked one.

## Build and test
```
node --test test/*.test.mjs     # rule unit tests
npm install --no-save onnxruntime-web@1.20.1
PI17_MODEL=<path>/nsfw.onnx node tools/build.mjs   # dist/chrome, dist/firefox (+ zips); fails without model/runtime
node test/e2e.mjs <chrome>          # websites + Safe Search, real Chrome for Testing / Chromium
node test/e2e-images.mjs <chrome>   # image checking, synthetic images only
PI17_STUB_AI=1 node tools/build.mjs # TEST build with a fake classifier for wiring checks; never publish
```

## Install for testing
Chrome / Edge: `chrome://extensions` (or `edge://extensions`) → Developer mode → Load unpacked → `dist/chrome`.
Firefox: `about:debugging` → This Firefox → Load Temporary Add-on → `dist/firefox/manifest.json`.

## Limits
Not active in private windows unless allowed ("Allow in Incognito"); anyone can remove the extension
(policy-based force install is a later step); images are not checked when the site serves them as `blob:` addresses, as CSS backgrounds, inside
closed shadow DOM, or as video; animated GIFs are judged by their first frame; the AI can be wrong both
ways. Firefox: web-ext lint reports a dynamic import inside ONNX Runtime Web (third-party code) that
add-on review may ask about. A test-only forced level (`testForceLevel`) is honoured only for unpacked installs.
