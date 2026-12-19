# Phase 2 — Windows PC & laptop: architecture plan

Goal: the same three rules as Android (allow normal, permanently blur suggestive, block explicit),
using only Windows-supported mechanisms, with the same honesty about coverage.
Nothing from Android (`VpnService`, `MediaProjection`, Photo Picker) is assumed to exist on Windows.

## Technology choice

| Option | Verdict |
|---|---|
| **Kotlin/JVM + Compose for Desktop** | **Chosen.** Reuses `:core-engine` unchanged (policy, video aggregation, domain matching, DNS codec — already 41 tests). Same UI toolkit and design language as Android. Packaged with `jpackage` as an MSI that bundles its own Java runtime. |
| C# / .NET + WinUI | Most native, but every rule and the DNS codec would be rewritten and re-tested in a second language. Reconsider only if JVM memory use (~120–180 MB) is a problem. |
| Electron | Heavier than the JVM and still needs a native helper for DNS and capture. |

AI on Windows: the same nsfw_model, exported to **ONNX** in CI (tf2onnx) and run with
**ONNX Runtime for Java** (CPU; DirectML later for GPU). TFLite has no supported Windows Java runtime.

## Protection layers on Windows

| Layer | Mechanism | Needs | Coverage / limits |
|---|---|---|---|
| A. Website protection | **Local DNS filter** (`desktop-dns`) listening on 127.0.0.1:53 and [::1]:53; Windows network adapters pointed at it with `Set-DnsClientServerAddress`; previous settings saved and restored | Administrator rights once (installer/service) | All browsers/apps using system DNS. Browsers with their own DoH (Firefox TRR, Chrome/Edge "secure DNS" with a custom provider) bypass it → Phase 3 extension and browser policies close this gap. VPN clients may override DNS. |
| B. Browser protection | Phase 3 extension (Chrome/Edge/Firefox) blurs/blocks images inside pages | Extension install | Best in-page coverage on desktop. |
| C. Screen Guard | `Windows.Graphics.Capture` (shows the yellow capture border) or GDI desktop duplication at low resolution, ~1 fps, on-device ONNX inference; topmost click-through-blocking overlay window on the affected monitor | User starts it; visible tray icon | Protected/DRM windows appear black. Same 1–3 s detection delay as Android. |
| D. Local media | Folder or file picker → scan → protected viewer inside 17π | User selection only | Never modifies files. |

## Components

```
:core-engine        (existing, shared)    policy, aggregation, DomainMatcher, DNS codec
:desktop-dns        (milestone 2.1, NEW)  DNS proxy server, upstream client, safe search,
                                          Windows DNS configure/restore, CLI
:desktop-ai         (2.2)                 ONNX Runtime classifier implementing the same scores
:desktop-app        (2.3)                 Compose Desktop UI (dashboard, settings, privacy),
                                          tray icon, Screen Guard, media viewer
installer           (2.4)                 jpackage MSI; Windows Service for the DNS filter
                                          (runs as LocalService, auto-start), app runs per-user
```

The DNS filter runs as a **Windows Service** so it keeps working when the UI is closed and starts
before login. The UI talks to it over a localhost-only named pipe (status, counters, settings).

## Privacy (same rules as Android)
On-device only, no analytics, no account. The DNS service counts blocks but never logs domain names.
Screen frames are analysed in memory and discarded. Uninstall restores the previous DNS settings.

## Tamper resistance (honest)
A standard (non-admin) Windows user cannot stop a service or change adapter DNS, so on a family PC
where the child uses a standard account, protection is meaningfully harder to remove. An administrator
can always remove it. The app will say this plainly. No kernel drivers in Phase 2.

## Milestones
| # | Deliverable | Test |
|---|---|---|
| 2.1 ✅ | `desktop-dns`: working DNS filter + configure/restore + CLI | JVM tests with a fake upstream; Windows CI run |
| 2.2 ✅ | ONNX model export in CI + `desktop-ai` classifier | Done 2026-12-10: Windows CI, 6.7 ms/inference |
| 2.3 ✅ | Compose Desktop app: dashboard, website protection control, privacy center, media scan | Done 2026-12-10: MSI built, packaged exe smoke-tested on Windows CI |
| 2.3b | Shrink MSI (strip non-Windows ONNX natives, trim runtime) | PARTIAL: MSI 211 → 127.6 MB (ONNX filtered to Windows natives, core icons, ProGuard shrink-only in release build; smoke test passes). Goal under 100 MB still open; next: trim JRE modules. Obfuscation/optimization broke the app (hang), so keep them off |
| 2.4 | Screen Guard for Windows | ✅ CI (run 50543960501): 9 unit tests; packaged app self-test on windows-latest — shield hidden from capture (guard sees magenta test window under it), click-through on, 8 frames analysed with the real model, ~144 ms per check, no errors. Still needs: manual test on a real PC with real content, multi-monitor, high-DPI |
| 2.5 | Background Windows service + install/uninstall with DNS restore | ✅ CI: 7 service unit tests + 25 DNS tests; windows-latest E2E: install (auto start, LocalSystem), explicit domain → 0.0.0.0 and wikipedia resolves through the service, opening the app does not undo it, stop restores DNS, start re-applies, uninstall removes service and restores every adapter (IPv4 + IPv6). Found and fixed an IPv6 restore bug. Open: MSI uninstall does not remove the service by itself (press Remove first); real-PC reboot test; named-pipe control (status file used instead) |

## Resource budget (8 GB laptop)
DNS service: target < 60 MB RAM, ~0 % CPU when idle. Screen Guard: one inference per second at
224 px (~20–40 ms on a laptop CPU). Builds run on GitHub's Windows runners, not the laptop.
