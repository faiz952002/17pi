# Release configuration

- `release` build type: R8 minify + resource shrinking, `proguard-rules.pro` keeps LiteRT and Room classes.
- Signing is read from `keystore.properties` (git-ignored). Copy `keystore.properties.example`,
  create a keystore in Android Studio (Build → Generate Signed Bundle/APK → Create new), and keep the
  `.jks` and passwords **outside Git** and backed up — losing them means you cannot update the app.
- Build: `gradlew :app:bundleRelease` (Play) or `gradlew :app:assembleRelease` (APK).

## Before publishing on Google Play
- Data safety form: no data collected/shared (matches docs/privacy/PRIVACY_POLICY.md).
- Declare the VPN use (Play's VpnService policy) and the `specialUse` foreground service.
- Justify `SYSTEM_ALERT_WINDOW` + MediaProjection for Screen Guard; Play may require a demo video.
- Content rating questionnaire; privacy policy URL; verify the AI model licence (docs/ai/MODEL.md).
