# Test report — Phase 1

_Last updated: 2026-12-10 (Phase 1.1)_

## Executed

**`:core-engine` JVM unit tests — 41 run, 41 passed, 0 failed.**
Run in the development container with the Kotlin 2.0.21 compiler and JUnit 4.13.2 (offline;
not through Gradle). Re-run on your machine with `gradlew :core-engine:test`.

| Suite | Tests | Covers |
|---|---|---|
| ThresholdPolicyTest | 10 | normal / suggestive / explicit classification, medium-confidence blur, low-confidence allow (false-positive guard), inclusive boundaries, custom thresholds, invalid config rejected, 5-class label mapping |
| VideoAggregationTest | 8 | clean video, empty video, single explicit frame does **not** block whole video, single suggestive frame ignored, consecutive explicit → block, ratio → block, sustained suggestive → blur, live smoother hysteresis |
| DomainAndDnsTest | 13 | suffix matching, look-alike domains not blocked, allow-list wins, hosts-file parsing, Safe Search mapping, DNS query round-trip, sinkhole answer, malformed/response packets rejected, Safe Search answer records, filter verdicts, IPv4/UDP round-trip + header checksum, non-UDP/IPv6 ignored |
| PermanentProtectionTest | 8 | blur/block never relaxed by re-scan, escalation allowed, stored level restored after restart, unreadable stored value fails closed to BLOCK, no double counting, display rules (BLOCK shows nothing, BLUR never shows original) |
| SeedListTest | 2 | every seed line valid & unique; ordinary sites (wikipedia, google, youtube, quran.com…) not blocked |

One real bug was found and fixed during this run: the list parser accepted malformed lines
such as `bad host!` as the single-label domain `bad`.

Phase 1.1 also fixed a gap: an unreadable stored level used to be treated as "no record" and
could have been relaxed by a re-scan; it now fails closed to BLOCK.

## Continuous integration (GitHub Actions)

`.github/workflows/android.yml` runs on every push to `main`: engine tests, app unit tests,
**debug APK build** (downloadable as the `17pi-debug-apk` artifact), lint, and the instrumented
tests on an API 34 emulator.

**First run — 2026-12-10, run 48451640589, commit 012d664: all green.**
- Engine unit tests: passed · App unit tests: passed · **Debug APK built** (artifact `17pi-debug-apk`, ~24 MB)
- Android lint: passed
- Instrumented tests on API 34 emulator (DatabasePersistenceTest, LocalCryptoTest,
  PermanentBlurTest): job passed. Per-test details are in the `instrumented-reports` artifact.

This means the whole `:app` module compiles with the declared dependency versions.

**Run 48453827497 — 2026-12-10, commit 745f936: all green, now with the AI model.**
- Prepare AI model: nsfw_model v1.1.0 downloaded, converted to TFLite, verified
  (input `[1,224,224,3]` float32 → 5 probabilities summing to 1). Artifact `nsfw-model` ~5.7 MB.
- Debug APK built **with the model inside** (checked by listing the APK).
- Emulator job passed, including the new ClassifierOnDeviceTest (model loads through LiteRT,
  reports Ready at 224 px, returns valid scores for synthetic images, handles large and
  non-square bitmaps). These tests skip if the model is missing; the model was added to this
  build, so confirm in the `instrumented-reports` artifact that they show as passed, not skipped.

**Not measured yet:** accuracy. Synthetic images only prove the pipeline works, not that
classification is correct. Thresholds still need calibration (CALIBRATION.md).

## Instrumented suites (executed in CI on an emulator; still to run on a physical phone)

| Test | Covers |
|---|---|
| DatabasePersistenceTest | real-events-only statistics, ALLOW never counted, 90-day retention delete, media record persistence |
| LocalCryptoTest | Keystore AES-GCM round-trip, fresh IV, tamper rejection, hash stability |
| PermanentBlurTest | fine detail destroyed, output size bounded |
| ClassifierOnDeviceTest | bundled model loads via LiteRT, valid scores, odd bitmap sizes |

Run: `gradlew :app:connectedDebugAndroidTest` with the phone connected.

## Not yet done

- No on-device runs of: VPN filtering, permission denial/revocation flows, app restart,
  Screen Guard, battery measurement, offline behaviour.
- No model accuracy numbers — no model is installed yet; see CALIBRATION.md.

## Manual test checklist (physical phone)

1. Fresh install → splash → welcome → permissions explained → notification prompt (Android 13+).
2. Dashboard shows 0 blocked / 0 blurred, "Protection off", "Model not installed".
3. Protection → turn on website protection → Android VPN dialog → accept → key icon + notification.
4. Open a seed-list domain in Chrome → fails to load. Open wikipedia.org → loads.
5. Google search → results page shows SafeSearch locked on.
6. Dashboard Blocked count increases by 1 per blocked domain per 30 s.
7. Deny the VPN dialog → toggle stays off, no crash. Revoke in Settings → VPN → app shows off.
8. Reboot → protection restarts (if it was on).
9. Turn on Private DNS → Device status shows the warning.
10. With a model installed: Media scan → pick items → normal shown, suggestive blurred (no
    reveal anywhere, still blurred after force-stop + reopen), explicit shows shield only.
11. Screen Guard: grant overlay → start → consent → notification. Stop from notification.
12. Privacy center → Delete all data → counters 0, media list empty.
13. Airplane mode: media scan still works (offline); websites fail as expected.
14. Battery: Settings → Battery usage after 1 h with website protection only; record result here.

## Phase 2.1 — Windows DNS filter (`desktop-dns`)

**Executed in the dev container (offline compiler + JUnit): 22 tests, 22 passed.** Also passed on Windows in CI.
- DnsProxyServerTest (11): sinkhole for blocked domains without contacting upstream, ordinary
  domains forwarded unchanged (IDs preserved), allow-list wins, Safe Search for Google/YouTube,
  Safe Search can be disabled, dead upstream → SERVFAIL (Safe Search fails closed), spoofed
  upstream reply with wrong ID rejected, garbage ignored and server keeps working, 64 parallel
  queries all answered correctly, live filter update, port released on close.
- WindowsDnsConfiguratorTest (9): snapshot parsing drops junk and an injection attempt, DHCP
  restore, manual servers restored and loopback never restored, backup written once and deleted
  after restore, failures surfaced, IP validation, CLI options, bundled seed list loads.
- Manual live run: filter on 127.0.0.1:5353 answered a blocked domain with 0.0.0.0 and forwarded
  a normal domain to the upstream and returned its reply.

**Windows CI job** (`windows-dns`) runs the tests on Windows, then an end-to-end check: filter on
port 53, `seventeenpi-dns configure` switches the runner's DNS, real lookups via `Resolve-DnsName`
(explicit → 0.0.0.0, wikipedia → real address, Google → SafeSearch address), then `restore`.

**Windows end-to-end — CI run 2026-12-10, commit 2e962c6: passed** (GitHub windows-latest runner):
- Filter listening on 127.0.0.1:53 and [::1]:53 with 40 seed domains, Safe Search on.
- `configure` pointed "Ethernet 3" and "vEthernet (nat)" at 127.0.0.1.
- `Resolve-DnsName www.pornhub.com` → **0.0.0.0** (blocked) · `wikipedia.org` → 208.80.154.224 (normal)
  · `www.google.com` → 216.239.38.120 (forcesafesearch.google.com).
- `restore` returned "Ethernet 3" to its original 168.63.129.16 and kept "vEthernet (nat)" at its
  original 127.0.0.1.

Bugs found and fixed through these Windows runs:
1. Launcher name starting with a digit broke the generated `.bat` (`%17PI_...%` read as `%1`) → renamed `seventeenpi-dns`.
2. `configure` aborted on an "Up" adapter without DNS settings → now skips such interfaces, fails only if none work.
3. `restore` dropped a user's own loopback resolver → now restores the original settings exactly.
4. PowerShell scripts now sent with `-EncodedCommand` to avoid Windows quoting problems.

Not yet tested on a real home PC/laptop. Not yet a Windows Service (milestone 2.5): the filter
must be running for DNS to work while configured — run `restore` before stopping it.

## Phase 2.2 — AI on Windows (`desktop-ai`) and model consistency

**CI run 2026-12-10, commit 557dd8f — all jobs green.**

Model pipeline:
- Android TFLite now uses **float16** weights (12.3 MB). Desktop uses float32 ONNX (24.5 MB).
- New agreement check (export_onnx.py) found that the earlier int8 dynamic-range TFLite differed
  from the original model by up to **0.103** in probability (mid-grey probe) — enough to flip
  decisions near the thresholds. With float16 the largest difference is **0.023**
  (others 0.001–0.003); the check now fails the build above 0.03.

Windows runner (`windows-ai`), real ONNX model, synthetic images only:
- ImagePreprocessorTest 5/5 passed · OnnxClassifierTest 6/6 passed (loads at 224 px, valid
  probabilities, deterministic, odd sizes and non-image files, missing model reported).
- **Average inference 6.7 ms** per image on the CI CPU (budget for 1 fps Screen Guard: 500 ms).
- CLI: `seventeenpi-ai classify` on a generated solid-blue PNG → `ALLOW (explicit=0.22 suggestive=0.07 safe=0.72)`.

Android emulator job: 11 instrumented tests started and finished with the new float16 model
(database 3, crypto 3, permanent blur 2, on-device classifier 3), none failed.

Observation for calibration: plain synthetic images get explicit ≈ 0.16–0.22 (mostly from the
"hentai" class on flat colours/gradients). That is below the Standard (0.45) and Strict (0.30)
blur thresholds, but it shows why thresholds must be calibrated on real, licensed data.
Accuracy on real images is still not measured.

## Phase 2.3 — 17π for Windows app (`desktop-app`)

**Offline (dev container): CoreLogicTest 10/10 passed** — filter starts before DNS is switched;
DNS restored before the filter stops; failed DNS switch stops the filter and undoes; a filter that
cannot start never touches DNS; if restore fails the filter keeps running (internet keeps working);
start-up recovery restores DNS left behind by a crash; media levels permanent across restarts,
stored without file names, case-insensitive Windows paths, corrupted record fails closed;
counters numbers-only; desktop blur destroys detail.

**Windows CI — run 2026-12-10, commit 9206ed5: passed.**
- `:desktop-app:test` passed on Windows; `createDistributable` and `packageMsi` succeeded.
- Packaged `SeventeenPi.exe` launched with `--smoke-test`: real window opened, bundled ONNX model
  loaded, clean exit → `SMOKE OK model=Ready(224) web=OFF`.
- MSI produced: `SeventeenPi-1.0.0.msi`, **211 MB** (artifact `17pi-windows-msi`).

Not tested yet: switching website protection ON from the app's UI on a real PC (needs the app to
run as administrator; the same filter + configure path passed its own Windows end-to-end test),
media scan with real images, a full install/uninstall of the MSI.

Known issue: MSI size. ONNX Runtime's jar bundles native libraries for every OS; stripping the
non-Windows ones and trimming the Java runtime should bring it well under 100 MB.
