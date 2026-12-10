# seventeenpi-dns — Windows website protection (Phase 2.1)

Download `17pi-dns-windows` from the latest GitHub Actions run, unzip, then in an
**Administrator** PowerShell inside the unzipped `bin` folder:

```powershell
.\seventeenpi-dns.bat check www.pornhub.com     # dry run, no changes
.\seventeenpi-dns.bat run                        # start the filter (keep this window open)
# in a second Administrator window:
.\seventeenpi-dns.bat configure                  # point Windows DNS at the filter
.\seventeenpi-dns.bat restore                    # put your original DNS back (do this before closing the filter)
```

Needs Java 17+ (the Phase 2.5 installer will bundle it). If the filter stops while DNS is
configured, websites will not load until you run `restore` — the Windows Service in milestone 2.5
removes this risk.
