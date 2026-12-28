# Permissions

| Permission | Requested when | Purpose | Revoke |
|---|---|---|---|
| `POST_NOTIFICATIONS` (13+) | End of onboarding (optional) | Visible notice while protection runs | App notification settings |
| VPN consent (`BIND_VPN_SERVICE`) | Turning on Website protection | Local DNS filter | Settings → VPN, or toggle off |
| `FOREGROUND_SERVICE`, `_SPECIAL_USE`, `_MEDIA_PROJECTION` | Install-time (normal) | Run protection visibly with a notification | Stop the feature |
| `SYSTEM_ALERT_WINDOW` | User grants in Settings for Screen Guard | Draw the protective shield | Settings → Display over other apps |
| MediaProjection consent | Every Screen Guard start | Analyse screen frames on-device | Stop button / notification |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Install-time (normal) | Forward allowed DNS; detect Private DNS / other VPN | — |
| Accessibility service (`ShortFormGuardService`) | User turns on in Accessibility settings, after 17π's disclosure | Blocking what the person chose: for blocked apps only the package name of the window that opened (→ home); inside YouTube and Instagram screen element ids (Shorts/Reels → Back). No text, pictures or history kept or sent | Settings → Accessibility, or the switches in Protection |
| `RECEIVE_BOOT_COMPLETED` | Install-time (normal) | Restart website protection after reboot if it was on | Turn protection off |

**Not requested:** storage/media read (Photo Picker is used), camera, microphone, location,
contacts, SMS, accounts, device admin.
