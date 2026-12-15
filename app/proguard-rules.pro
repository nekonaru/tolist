# Room keeps its generated implementations through consumer rules.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class androidx.room.** { *; }
