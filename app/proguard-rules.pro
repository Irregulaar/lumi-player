# Lumi release rules. Minification is disabled in v1, these are here for future use.

# yt-dlp / Jackson reflection
-keep class com.yausername.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Media3
-dontwarn androidx.media3.**
