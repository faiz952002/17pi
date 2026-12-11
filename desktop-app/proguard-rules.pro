# Phase 2.3b — ProGuard rules for the release build.
# ONNX Runtime calls into native code through JNI, so its classes must keep their names.
-keep class ai.onnxruntime.** { *; }
# Entry point and the app itself (loaded by name from the launcher and the smoke test).
-keep class com.seventeenpi.** { *; }
# kotlinx-datetime references optional serializer classes that are not shipped; they are never used here.
-ignorewarnings
