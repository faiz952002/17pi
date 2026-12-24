# Release signing

- `signing.enc` — the permanent release keystore and its passwords, encrypted with AES-256
  (`openssl enc -aes-256-cbc -pbkdf2 -iter 600000`). Useless without the passphrase.
- The key was created inside GitHub Actions (job "signing-setup") and locked with the owner's own passphrase.
  The passphrase exists only as the GitHub secret `SIGNING_PASSPHRASE` and with the owner; the developer never saw it.
  Losing it means future versions can no longer update installed apps.
- `signing-cert.sha256` — SHA-256 of the public signing certificate; CI refuses to publish an APK with any other key.

Publishing: raise `versionCode`/`versionName` in `app/build.gradle.kts`, add `release/notes/vX.Y.Z.md`, push to main. After all tests pass CI creates tag and release `vX.Y.Z`.
Permanent download link: https://github.com/faiz952002/17pi/releases/latest/download/17pi.apk
