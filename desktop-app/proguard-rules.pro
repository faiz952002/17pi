# Phase 2.3b — ProGuard rules for the release build.
# ONNX Runtime calls into native code through JNI, so its classes must keep their names.
-keep class ai.onnxruntime.** { *; }
# Entry point and the app itself (loaded by name from the launcher and the smoke test).
-keep class com.seventeenpi.** { *; }
# kotlinx-datetime references optional serializer classes that are not shipped; they are never used here.
-ignorewarnings
# Compose Desktop finds its Main dispatcher (kotlinx-coroutines-swing) through ServiceLoader.
# Without these rules the app starts but the UI thread never runs, so the smoke test hangs.
-keep class kotlinx.coroutines.** { *; }
-keep class * implements kotlinx.coroutines.internal.MainDispatcherFactory { *; }
# Skia/Skiko draw the UI and load native libraries by name.
-keep class org.jetbrains.skia.** { *; }
-keep class org.jetbrains.skiko.** { *; }
# Shrink only: renaming and optimizing can break name-based lookups used by Compose and Skiko.
-dontobfuscate
-dontoptimize
# JNA (Screen Guard) builds proxies for library interfaces and loads its native dispatcher by name.
-keep class com.sun.jna.** { *; }
-keep interface com.sun.jna.** { *; }
# The service main / handler are JNA callbacks (com.sun.jna is kept above; app classes are kept by com.seventeenpi.**).
