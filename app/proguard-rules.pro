# LiteRT (TensorFlow Lite runtime) uses JNI; keep its classes.
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**

# Room entities are referenced reflectively by generated code.
-keep class com.seventeenpi.data.db.** { *; }
