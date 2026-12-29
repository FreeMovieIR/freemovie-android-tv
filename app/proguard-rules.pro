# Keep kotlinx.serialization generated serializers
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class ir.freemovie.tv.**$$serializer { *; }
-keepclassmembers class ir.freemovie.tv.** { *** Companion; }
-keepclasseswithmembers class ir.freemovie.tv.** { kotlinx.serialization.KSerializer serializer(...); }

# Retrofit & OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keepclassmembers,allowshrinking,allowobfuscation interface * { @retrofit2.http.* <methods>; }

# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class *
-keepclassmembers @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# Koin
-dontwarn org.koin.**
-keepclassmembers class * { @org.koin.** <methods>; }

# Media3 / ExoPlayer
-keep class androidx.media3.decoder.** { *; }
-dontwarn androidx.media3.**
