# Website protection (Module A)

- A local VPN that routes **only** DNS (to 10.111.222.1). No other traffic enters the tunnel.
- Each lookup: block list → sinkhole `0.0.0.0`/`::`; Safe Search hosts → their strict endpoints
  (`forcesafesearch.google.com`, `restrict.youtube.com`, `strict.bing.com`, `safe.duckduckgo.com`);
  everything else forwarded unchanged.
- Resolver for allowed lookups (Settings): Cloudflare for Families `1.1.1.3` (adds a second
  adult filter; default) or Cloudflare `1.1.1.1`.
- Domain database: bundled seed list (`assets/blocklists/seed.txt`) + an optional imported
  hosts/domain list + user additions. Allow-list always wins.
- Block counts are recorded; domain names are not.

## For the strongest setup
1. Settings → Network → VPN → 17π → **Always-on VPN** (and optionally "Block connections without VPN").
2. Settings → Network → **Private DNS → Off** (otherwise DNS-over-TLS may bypass the filter).
3. In Chrome: Settings → Privacy → **Use secure DNS → Off** (or "With your current provider").
4. Battery: set 17π to Unrestricted (see the in-app Battery guide).

## Importing a larger list
Any hosts-format (`0.0.0.0 domain`) or one-domain-per-line text file works (limit 500,000).
Choose a maintained, openly licensed adult-content list you trust, download it on the phone,
then Blocked websites → Import list file.
