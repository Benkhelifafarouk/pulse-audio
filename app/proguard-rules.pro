# Pulse Audio keeps its own rules minimal. AndroidX libraries ship their own consumer rules.
# Media3 uses reflection for some extractors/renderers in release builds.
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Room generated implementations are referenced by name at runtime.
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
