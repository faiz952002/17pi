# Test report — Phase 1

_Last updated: 2026-12-06_

## Executed

**`:core-engine` JVM unit tests — 33 run, 33 passed, 0 failed.**
Run in the development container with the Kotlin 2.0.21 compiler and JUnit 4.13.2 (offline;
not through Gradle). Re-run on your machine with `gradlew :core-engine:test`.

| Suite | Tests | Covers |
|---|---|---|
| ThresholdPolicyTest | 10 | normal / suggestive / explicit classification, medium-confidence blur, low-confidence allow (false-positive guard), inclusive boundaries, custom thresholds, invalid config rejected, 5-class label mapping |
| VideoAggregationTest | 8 | clean video, empty video, single explicit frame does **not** block whole video, single suggestive frame ignored, consecutive explicit → block, ratio → block, sustained suggestive → blur, live smoother hysteresis |
| DomainAndDnsTest | 13 | suffix matching, look-alike domains not blocked, allow-list wins, hosts-file parsing, Safe Search mapping, DNS query round-trip, sinkhole answer, malformed/response packets rejected, Safe Search answer records, filter verdicts, IPv4/UDP round-trip + header checksum, non-UDP/IPv6 ignored |
| SeedListTest | 2 | every seed line valid & unique; ordinary sites (wikipedia, google, youtube, quran.com…) not blocked |

One real bug was found and fixed during this run: the list parser accepted malformed lines
such as `bad host!` as the single-label domain `bad`.

## Written, NOT yet executed (need Android SDK + a phone)

| Test | Covers |
|---|---|
| DatabasePersistenceTest | real-events-only statistics, ALLOW never counted, 90-day retention delete, media record persistence |
| LocalCryptoTest | Keystore AES-GCM round-trip, fresh IV, tamper rejection, hash stability |
| PermanentBlurTest | fine detail destroyed, output size bounded |

Run: `gradlew :app:connectedDebugAndroidTest` with the phone connected.

## Not yet done

- **The `:app` module has not been compiled** — the container has no Android SDK or network
  access to Google's Maven. A source parse found no syntax errors, but type errors can only be
  ruled out by building in Android Studio. **No APK has been built yet.**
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
