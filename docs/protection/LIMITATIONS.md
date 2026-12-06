# Known platform limitations (Android)

These are limits of Android, not bugs, and the app states them to the user.

| Area | Limitation |
|---|---|
| Website protection | Apps/browsers using their own encrypted DNS (DoH/DoT) or a hard-coded IP can bypass DNS filtering. Private DNS (strict) bypasses it — Device status warns. Only one VPN can run at a time. DNS over TCP is not handled (rare). Domain filtering cannot see individual pages/images on mixed sites (e.g. social networks). |
| Screen Guard | Android asks for consent every session; some versions end the session on screen lock. `FLAG_SECURE` windows (banking, some streaming apps, incognito tabs) are captured as black and cannot be analysed. Detection takes ~1–3 s, so content may be briefly visible. Rotation changes are not yet handled (capture keeps the start orientation). Uses noticeably more battery. Google Play reviews MediaProjection + overlay use carefully. |
| Browser protection (Module B) | Android Chrome does not support extensions, so in-page blurring inside Chrome is not possible on Android. Covered on Android by Website protection + Screen Guard; the desktop browser extension is Phase 3. |
| Media scan | Works on items the user picks; it does not and cannot change how other gallery apps display files. |
| Tamper resistance | App-level only. Anyone with access to Android settings can stop the VPN, revoke permissions or uninstall the app. True lock-down requires a device-owner/MDM or Family Link setup, which is a separate product decision. |
| AI | No classifier is perfect: both false positives and misses happen. Thresholds must be calibrated (docs/testing/CALIBRATION.md). |
