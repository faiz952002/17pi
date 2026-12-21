# 17π Android — VPN and DNS filtering security review (21 Dec 2026)

Scope: `FilterVpnService`, `UpstreamResolver`, `core-engine` DNS code (`DnsMessage`, `Ipv4UdpPacket`,
`DnsFilter`, `DomainRules`), statistics storage, manifest. Method: code review + unit tests +
emulator tests in CI. Reviewer: the developer (Claude); not an independent audit.

## How it works (verified in code)
- `VpnService.Builder`: address 10.111.222.2/32, DNS server 10.111.222.1, **route only 10.111.222.1/32**.
  Only packets to the fake DNS address enter the tunnel; all other traffic bypasses it.
- 17π's own traffic is excluded (`addDisallowedApplication`) and upstream sockets use `protect()`, so no loops.
- Each UDP/53 packet is parsed (`Ipv4UdpPacket.parse`, `DnsMessage.parseQuery`); anything else is dropped.
- Blocked names: answered locally with 0.0.0.0 / :: (other types: empty NOERROR). Not sent upstream.
- Safe Search names: answered locally with the A records of the engine's safe host; AAAA/HTTPS get an
  empty answer, so IPv6 cannot bypass the safe host. If the safe host cannot be resolved: SERVFAIL (fail closed).
- Allowed names: forwarded unchanged to the chosen resolver (Cloudflare 1.1.1.3/1.0.0.3 or 1.1.1.1/1.0.0.1), UDP port 53.

## Findings and fixes
| # | Finding | Risk | Status |
|---|---------|------|--------|
| 1 | Android upstream accepted the first UDP packet on the socket without checking source, transaction ID or question | Off-path DNS spoofing (an attacker must guess the random source port, then any reply was accepted) | **Fixed**: reply must come from the server's port 53 and `DnsMessage.isResponseTo` must match ID, QR flag, opcode and question; others are ignored until timeout. Tests added. |
| 2 | A coroutine was started for every query before the 32-request limit applied | A flooding app could exhaust memory | **Fixed**: `tryAcquire`; beyond 32 in flight the query gets SERVFAIL immediately. |
| 3 | Duplicate-count guard kept recently blocked domain names in memory | Names in RAM while running (never stored) | **Fixed**: keyed by a hash of the name. |
| 4 | Privacy center said nothing but DNS leaves the phone, but the new update check contacts GitHub daily | Inaccurate privacy statement | **Fixed**: text updated in Privacy center and the new VPN screen. |
| 5 | Upstream DNS is plain UDP (not encrypted) | The network/ISP can see allowed website names (same as without 17π) | **Disclosed** in app. Improvement planned: DNS-over-HTTPS upstream. |
| 6 | DNS over TCP (truncated answers) is not handled | Rare large answers fail (no bypass) | **Disclosed**; acceptable. |
| 7 | Private DNS / apps with their own DoH, another VPN | Filter bypass | **Disclosed**; Device status warns; `onRevoke` stops and reports. |

## Data collection (verified)
- No domain names, URLs or browsing history are written to disk. Statistics rows hold only
  timestamp, source (`WEBSITE`) and level (`BLOCK`); kept 90 days (`RetentionWorker`).
- Logs: no domain or URL is ever logged (only "VPN stopped" with an exception).
- Notifications contain no website names. App backup is disabled (`allowBackup=false`, extraction rules).
- The VPN service is not exported and requires `BIND_VPN_SERVICE`; cleartext HTTP is not permitted (targetSdk 35 default).

## Tests
- core-engine: response validation (wrong ID, echoed query, other name, other type, case, truncation), filter,
  packet parsing, Safe Search, YouTube switch — 58 tests.
- Emulator CI: app tests, dashboard UI test, update-keeps-data test.
- Not covered: a live on-device spoofing test; review by an independent security firm.
