-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers enum * { *; }

# Keep JNI bridge and native DTOs intact
-keep class ru.stormgames.wiiu.NativeCore { *; }
-keep class ru.stormgames.wiiu.RomInfo { *; }
-keep class ru.stormgames.wiiu.** { *; }

# Keep app models, preferences, RetroAchievements, and Dual-Mirror Updater DTOs
-keep class com.stormwiiu.emulator.model.** { *; }
-keep class com.stormwiiu.emulator.data.** { *; }
-keep class com.stormwiiu.emulator.update.** { *; }
-keep class com.stormwiiu.emulator.vulkandriver.** { *; }
-keep class com.stormwiiu.emulator.sgw.** { *; }

# Keep Parcelables & standard JSON/Coil integrations
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
-keep class org.json.** { *; }
-keep class coil.** { *; }
-keep class * implements coil.fetch.Fetcher { *; }
-keep class * implements coil.fetch.Fetcher$Factory { *; }
