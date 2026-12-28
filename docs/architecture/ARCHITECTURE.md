# Architecture

## Principles
- **MVVM**: Compose screens observe `StateFlow` from ViewModels (`ProtectionViewModel`, `MediaViewModel`); ViewModels call repositories.
- **Pure engine module**: all decision logic lives in `:core-engine` (plain Kotlin/JVM). It has no Android dependency, so it is fast to test and can be reused by the Windows/macOS/browser phases.
- **Manual DI** (`AppContainer`): no annotation processing beyond Room, which keeps Gradle builds light on an 8 GB laptop.
- **Honest state**: every status shown comes from Android (VPN running, permission granted, Private DNS) or the local database. Nothing is simulated.

## Data flow

```
Photo Picker ─► MediaAnalyzer ─► ContentClassifier (LiteRT) ─► ContentScores
                    │                                             │
                    │ video: up to 24 frames ─► TemporalAggregator│
                    ▼                                             ▼
               MediaRepository ◄──────────── ThresholdPolicy ─► ALLOW / BLUR / BLOCK
                    │  (level never downgraded; URI encrypted)
                    ▼
               Room: media_item, protection_event ─► StatsRepository ─► Dashboard

Apps ─DNS─► TUN (10.111.222.1) ─► FilterVpnService ─► DnsFilter(DomainMatcher, SafeSearchRules)
                                     ├─ Block  → 0.0.0.0 / ::
                                     ├─ Safe   → resolve forcesafesearch/restrict/strict host
                                     └─ Forward→ UpstreamResolver (protected socket)

Screen ─MediaProjection─► ImageReader (360 px, 1 fps) ─► classifier ─► LiveFrameSmoother ─► ShieldOverlay
```

## Key decisions
| Decision | Why |
|---|---|
| DNS-only VPN route (`addRoute(DNS, 32)`) | Ordinary traffic never enters the tunnel → minimal battery, no TLS interception, no privacy risk |
| Own app excluded from VPN + `protect()` | Upstream lookups cannot loop back |
| Safe-search target resolution fails closed (SERVFAIL) | Never silently fall back to unfiltered search |
| Permanent blur from a 12-px intermediate | The original pixels are gone before anything is displayed; no reveal path exists in code |
| Media level never downgraded | Re-scanning with a different sensitivity cannot unblur |
| Screen Guard pauses sampling while shield is shown | Avoids feedback loops (classifying its own overlay) and flicker |
| No device admin. Accessibility only for Shorts/Reels blocking (Dec 2026) | Opt-in, limited by config to YouTube and Instagram, view ids only; rules in core-engine ShortFormRules |

## Modules (Gradle)
- `:core-engine` — `com.seventeenpi.engine`, `com.seventeenpi.engine.dns`
- `:app` — Android application; depends on `:core-engine`

Splitting `:app` further (`:core:ai`, `:feature:*`) is straightforward later, but each module adds configuration time; for an 8 GB machine two modules is the better trade-off now.

## Dependency versions (gradle/libs.versions.toml)
AGP 8.7.3 · Gradle 8.11.1 · Kotlin 2.1.0 · KSP 2.1.0-1.0.29 · Compose BOM 2024.12.01 · Room 2.6.1 ·
DataStore 1.1.1 · WorkManager 2.10.0 · LiteRT 1.0.1 · Navigation 2.8.5 · Lifecycle 2.8.7 · compileSdk/targetSdk 35 · minSdk 26.
Android Studio may offer newer versions; update together and re-run all tests.
