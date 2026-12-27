# 17π master plan: status of every phase (28 December 2026)

The owner's "Ultimate master project instructions" set ten phases. This report shows what was done, what was tested and
how, and what could not be done, with the reason. **No test result here is invented.** Where a number is given, it was
measured as described. "Not measured" means just that.

## Phase 1 — Project audit: done

Findings, all fixed in 0.6.3–0.7.0:

| Finding | Effect | Fix |
|---|---|---|
| A screen that does not change sent one frame only; Screen Guard needed 3 in a row | A feed you stopped scrolling was never covered | A still screen keeps its last result (0.6.3) |
| Android 14+ consent allowed "A single app" | Other apps (YouTube, Instagram) were never checked | Entire screen only (0.6.3); the person still taps Start |
| No warning when "Display over other apps" was off | Nothing happened, silently | A clear error (0.6.3) |
| The whole screen was covered with a card | The owner wanted only the picture blurred | Only the rows with the picture are blurred, no message (0.6.5) |
| "Delete all data" reset every setting | Would have been a way around the new lock | The lock and its wait are kept (0.7.0) |

How the model was checked: the APK's own model (`assets/models/nsfw.tflite`) was run on the owner's screenshots with
`tools/model/tflite_numpy.py`, splitting each screenshot the way Screen Guard does (whole + 2×3 tiles). On the
YouTube screenshot, two tiles scored 0.92 and 0.62 explicit. On the three Instagram screenshots, the highest-scoring
tile scored 0.81, 0.89 and 0.93. So the model did flag them; the bugs above were why nothing was covered.

## Phase 2 — A legal 100,000-image test set: NOT done

Reasons:
- This workspace cannot reach image sources: only GitHub and package registries are allowed, and the photo sites
  refused GitHub's runners as well.
- No dataset of explicit pictures was found whose licence clearly allows downloading and testing it like this. Such
  pictures must not be put in the repository.
- Claude does not collect explicit imagery.

Prepared instead: `tools/model/eval_folder.py` measures the app's exact decisions on any labelled folder
(`safe/ low/ medium/ high/`) on the owner's own computer. It reports, per label, how many pictures were allowed,
blurred or blocked, the false blur rate, the missed rate, precision, recall and the time per picture. Pictures never
leave that computer. The final test pictures should stay in a separate folder that is never used for tuning.

## Phase 3 — Comparison of AI models: NOT done (no test data, see Phase 2)

What is known without testing. Licences and sizes are from memory and **must be checked** before any use:

| Model | Licence (to verify) | Notes |
|---|---|---|
| GantMan nsfw_model, MobileNet v2 (in use) | MIT | 224 px, about 12 MB as float16 TFLite; 5 classes (drawings, hentai, neutral, porn, sexy) |
| Falconsai/nsfw_image_detection (ViT) | Apache-2.0 | ViT-base, about 340 MB; 2 classes (normal / nsfw); too big for 1 check per second on a phone without int8 |
| SwiftFormer XS | Apache-2.0 (architecture) | A mobile backbone, not a ready NSFW model: it would have to be trained, which needs licensed training data |
| NudeNet | Its licence must be read; some versions were AGPL | A detector with boxes (useful for "region" blur). AGPL would force the app's code to be released under AGPL |

No model was chosen (Phase 4): the owner's rule is "no winner without real results".

## Phase 5 — Image and video protection: done, not tested on a phone

- Only the part of the screen with the picture is blurred (whole rows), with no message; the app stays usable.
- Three strengths (core-engine `BlurStrength`): LOW (revealing) is a light blur, MEDIUM (explicit) a strong blur,
  and HIGH (clearly explicit) an opaque cover that keeps only the average colours.
- **Videos:** when a HIGH part is found while sound is playing, 17π sends Android's standard "pause" media key. The
  part stays covered until the screen changes.
- After scrolling, the new screen is checked again. A picture can be visible for 1–3 s.
- Tested by: core-engine unit tests (`ProtectionLockTest`), a build in CI, and emulator UI tests. **Not tested on a
  real phone with Instagram, YouTube or browsers.**

## Phase 6 — Battery, CPU, RAM, heat: NOT measured

Screen Guard runs up to 7 model runs per second while the screen changes (whole screen and 6 tiles), and none while it
is still. How to measure it on the phone: `adb shell dumpsys batterystats --reset`, use the phone for 30 min with
Screen Guard on, then `adb shell dumpsys batterystats com.seventeenpi`. Also `adb shell top -n 1 | grep seventeenpi`
for CPU and `adb shell dumpsys meminfo com.seventeenpi` for RAM.

## Phase 7 — Websites and Private DNS: existing feature, not re-tested on a phone

- **Private DNS** (`family.adguard-dns.com` or `family.cloudflare-dns.com`) blocks porn websites without the VPN. It
  works on Wi-Fi and mobile data, survives restarts, and Android applies it to all apps that use the system DNS.
- **Limits:** a normal app cannot set or lock Android's Private DNS. The person can change it in Settings at any
  time, and browsers with their own "secure DNS" setting can go around it. 17π shows whether a family filter is
  active and warns when the lock is on but websites are not blocked.
- **Device Owner** (looked into, not built): a device-owner app can set Private DNS
  (`DevicePolicyManager.setGlobalPrivateDnsModeSpecifiedHost`), forbid changing it
  (`DISALLOW_CONFIG_PRIVATE_DNS`), make the VPN always-on with lockdown, and block uninstalling. Becoming device owner
  needs `adb shell dpm set-device-owner ...` on a phone with no accounts (usually right after a factory reset).
  It is hard to undo and it is a big step, so it was not done. It would need the owner's separate, informed decision.
- **VPN stays optional:** it is never forced on.

## Phase 8 — Permanent porn-protection lock and consent: done (0.7.0)

- **Consent:** a Hindi + English screen in large text (Protection → Porn protection lock). It explains what is
  blocked, blurred and stopped, that there is no ordinary OFF, that other settings and the VPN stay the person's, and
  Android's limits. The lock turns on only after both boxes are ticked and the button is tapped.
- **What is locked:** Screen Guard has no OFF switch in the app and no Stop in its notification. "Delete all data"
  keeps the lock. The website status is shown, with a warning when neither the VPN nor a family Private DNS is on.
- **Recovery is open, not secret:** "Request unlock" starts a 24-hour wait, which can be cancelled; after it, "Turn
  the lock off". Setting the clock back does not shorten the wait (the latest time seen is used). There is no PIN to
  unlock.
- **Honest limits:**
  - Android always lets the person stop screen sharing (17π then notifies at once, with a button to start again) and
    uninstall the app.
  - Setting the phone's clock forward can shorten the wait.
  - Safe mode stops 17π.

## Phase 9 — Security and regression: partly

- **Done:** core-engine unit tests, CI build, emulator UI tests and the community database tests (all in CI).
- **Privacy:** pictures are checked on the phone and thrown away; nothing is uploaded; the lock state is in the app's
  private storage.
- **Not done:** tests on real phones (Android 10–15), app-update and restart tests with the lock on.

## Phase 10 — APK and documentation

- APK: https://github.com/faiz952002/17pi/releases/latest/download/17pi.apk (signed; installed copies update
  themselves).
- Docs: this report, `docs/` and the release notes.
