# Install & run (Windows laptop, 8 GB RAM, physical phone)

## One-time setup
1. Install **Android Studio** (latest stable). During setup install Android SDK Platform 35.
2. Close other heavy apps while building. Do **not** create an emulator — use your phone.
3. Phone: Settings → About phone → tap **Build number** 7 times → Developer options →
   enable **USB debugging**. Connect by USB and accept the "Allow USB debugging" prompt.

## Open and build
1. Android Studio → Open → select the `17pi` folder. Wait for Gradle sync (first time downloads
   dependencies; needs internet).
2. Add the AI model: put `nsfw.tflite` in `app/src/main/assets/models/` (see docs/ai/MODEL.md).
   The app also runs without it — AI features then show "Model not installed".
3. Select your phone in the device menu → **Run ▶**.

From a terminal in the project folder:
```bat
gradlew.bat :core-engine:test
gradlew.bat :app:assembleDebug
gradlew.bat :app:installDebug
gradlew.bat :app:connectedDebugAndroidTest
```
The debug APK is written to `app\build\outputs\apk\debug\app-debug.apk`.

## If the build is slow or runs out of memory
`gradle.properties` already limits Gradle to 2 GB and 2 workers. If needed lower
`org.gradle.jvmargs` to `-Xmx1536m`, and in Android Studio set
Settings → Appearance → System Settings → Memory → IDE max heap to 2048 MB.
