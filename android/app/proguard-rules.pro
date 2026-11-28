# Somnia R8 / ProGuard keep rules

# ONNX Runtime Android native JNI callbacks & session types
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

# Google Play Services Auth / Sign-In
-keep class com.google.android.gms.auth.** { *; }
-keep class com.google.android.gms.common.api.** { *; }
-dontwarn com.google.android.gms.**

# Keep Somnia models & BuildConfig
-keep class com.salirezam.somnia.model.** { *; }
-keep class com.salirezam.somnia.BuildConfig { *; }
