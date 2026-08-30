# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# org.json — keep for runtime reflection safety
-keep class org.json.** { *; }
-dontwarn org.json.**

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Hilt
-keepattributes *Annotation*
-dontwarn com.google.dagger.**

# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# osmdroid
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**
