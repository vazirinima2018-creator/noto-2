# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.nimavaziri.noto.data.backup.**$$serializer { *; }
-keepclassmembers class com.nimavaziri.noto.data.backup.** {
    *** Companion;
}
-keepclasseswithmembers class com.nimavaziri.noto.data.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.nimavaziri.noto.domain.sweetthoughts.**$$serializer { *; }
-keepclassmembers class com.nimavaziri.noto.domain.sweetthoughts.** {
    *** Companion;
}
-keepclasseswithmembers class com.nimavaziri.noto.domain.sweetthoughts.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.nimavaziri.noto.online.NotoPlaybackService { *; }

# Room entities, DAOs, and Database implementation
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.room.RoomDatabase$Callback
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }

# Keep BroadcastReceivers & Application entrypoints intact for AlarmManager & Reboot reminders
-keep class com.nimavaziri.noto.NotoApplication { *; }
-keep class com.nimavaziri.noto.MainActivity { *; }
-keep class com.nimavaziri.noto.reminder.** { *; }
