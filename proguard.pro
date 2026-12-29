# Unbolt Home release rules
-keep class com.unbolt.home.polyqon.** { *; }
-keepclassmembers class com.unbolt.home.polyqon.** { *; }
-dontwarn org.jetbrains.annotations.**
-dontwarn androidx.window.extensions.**
-dontwarn androidx.window.sidecar.**
-dontwarn com.skydoves.balloon.**
-dontwarn libcore.util.NativeAllocationRegistry
-dontoptimize
-dontobfuscate
