# R8 / ProGuard optimization rules for ACE Music Studio

# Keep Kotlin coroutines metadata
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontwarn kotlin.reflect.**

# OkHttp optional TLS providers (suppress harmless missing-class warnings in R8)
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Coil image loader
-dontwarn coil.**
