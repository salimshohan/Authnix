# Keep model classes safe if reflection/serialization is added later
-keep class app.authnix.model.** { *; }

# Keep ZXing QR code encoder
-keep class com.google.zxing.** { *; }

# Suppress warnings from ML Kit optional components
-dontwarn com.google.mlkit.**
