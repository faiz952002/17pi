# 17π browser extension (Phase 3.1)

Blocks explicit websites and keeps Safe Search on, inside the browser. It closes a gap the DNS
filter cannot: browsers that use their own encrypted DNS (DNS-over-HTTPS).

## What it does
- Explicit websites (same list as the Android and Windows apps, all subdomains) → "Blocked by 17π" page;
  images, video and scripts from those domains are cancelled.
- Safe Search: Google `safe=active`, Bing `adlt=strict`, DuckDuckGo `kp=1`, YouTube Restricted Mode header.
- Popup: status, number of blocked pages, switch off (asks first) / on.

## Privacy
Only `declarativeNetRequest` rules: the browser applies them itself. No content scripts, no background
code, nothing reads pages, history or typing. The only stored value is the number of blocked pages.
`<all_urls>` host access is required so redirects work whichever site links to a blocked one.

## Build and test
```
node --test test/*.test.mjs     # rule unit tests
node tools/build.mjs            # dist/chrome, dist/firefox (+ zips)
node test/e2e.mjs <chrome>      # real Chrome for Testing / Chromium; branded Chrome ignores --load-extension
```

## Install for testing
Chrome / Edge: `chrome://extensions` (or `edge://extensions`) → Developer mode → Load unpacked → `dist/chrome`.
Firefox: `about:debugging` → This Firefox → Load Temporary Add-on → `dist/firefox/manifest.json`.

## Limits
Not active in private windows unless allowed ("Allow in Incognito"); anyone can remove the extension
(policy-based force install is a later step); does not analyse images yet (milestone 3.2).
