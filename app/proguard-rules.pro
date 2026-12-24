# Kotlin coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.**

# MapLibre GL (native + style API)
-keep class org.maplibre.** { *; }
-keep interface org.maplibre.** { *; }
-dontwarn org.maplibre.**

# Play Services Location
-keep class com.google.android.gms.location.** { *; }
-dontwarn com.google.android.gms.**

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

-keep class com.ridevolume.app.service.RideTileService { *; }
-keep class com.ridevolume.app.service.SpeedVolumeService { *; }