<p align="center"><img src="release/brand/17pi-icon-512.png" width="160" alt="17π logo"></p>

# 17π — Android

**Block explicit content. Blur inappropriate content. Keep normal internet free.**

17π is an on-device content-protection app for Android, built with Kotlin, Jetpack Compose,
Material 3, Room, DataStore, WorkManager, the Android Keystore and LiteRT (TensorFlow Lite).

| Layer | What it does | How |
|---|---|---|
| Website protection | Blocks explicit domains in every browser/app that uses Android DNS; forces Safe Search | Local DNS-only VPN (`VpnService`) |
| Screen Guard | Detects explicit images in other apps and covers them | User-consented `MediaProjection` + on-device AI + overlay |
| Media scan | Checks photos/videos you pick; shows them through a protected viewer | Photo Picker + on-device AI |
| AI engine | Three levels: Allow / Permanent blur / Block | LiteRT model + `core-engine` policy |

## Project layout

```
core-engine/                 Pure Kotlin (no Android): thresholds, video aggregation,
                             domain matching, DNS + IPv4/UDP codec. Fast JVM tests.
app/src/main/java/com/seventeenpi/
  core/ai/                   ContentClassifier, LiteRtClassifier, MediaAnalyzer
  core/security/             LocalCrypto (Keystore AES-GCM), PermanentBlur
  core/permissions/          PermissionManager
  core/common/               Notifications, DeviceStatus, RetentionWorker
  data/db/                   Room database (events, media records)
  data/repositories/         Settings (DataStore), Stats, Media, Blocklist
  feature/onboarding/        Splash, Welcome, Permission explanation
  feature/dashboard/         Dashboard + ProtectionViewModel
  feature/protection/        Activation, AI status, Websites, Stats, Device, Battery
  feature/protection/vpn/    FilterVpnService, UpstreamResolver, BootReceiver
  feature/protection/screen/ ScreenGuardService, ScreenConsentActivity, ShieldOverlay
  feature/protection/media/  Media scan + protected viewer
  feature/settings/          Permission manager, Privacy center, Settings, About
  ui/                        Theme, shared components, navigation
docs/                        Architecture, AI model, privacy, permissions, testing, release, roadmap
```

## Quick start

See **[docs/release/INSTALL.md](docs/release/INSTALL.md)**. In short: open the folder in Android Studio,
add the AI model (see [docs/ai/MODEL.md](docs/ai/MODEL.md)), connect your phone with USB debugging, Run.

```bash
gradlew :core-engine:test        # engine unit tests (seconds, no phone needed)
gradlew :app:assembleDebug       # debug APK → app/build/outputs/apk/debug/
gradlew :app:connectedDebugAndroidTest   # instrumented tests on the connected phone
```

## Build on GitHub (no Android Studio needed)

Push to a GitHub repository: the **Android CI** workflow builds and tests the app and attaches the
debug APK to the run (Actions → latest run → Artifacts → `17pi-debug-apk`).

## Status

Phase 1 (Android foundation) — see [docs/testing/TEST_REPORT.md](docs/testing/TEST_REPORT.md) for exactly
what has and has not been executed, and [docs/protection/LIMITATIONS.md](docs/protection/LIMITATIONS.md)
for what Android does not allow.
