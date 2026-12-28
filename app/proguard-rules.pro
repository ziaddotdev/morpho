# R8 keep rules for the release build.
#
# The app has no JNI entry points of its own. ffmpeg and ffprobe ship as
# executables in jniLibs and are run as processes, so no native code calls back
# into Java or Kotlin, and there is no reflection anywhere in the app. The rules
# below cover those general cases anyway, so the first piece of either cannot be
# stripped silently, and they replace the blanket keep that disabled R8.

# Anything with a native method keeps its name and signature.
-keepclasseswithmembernames class * {
    native <methods>;
}

# The launcher activity, instantiated by name from the manifest.
-keep class com.ziadev.morpho.MainActivity { <init>(...); }

# Classes looked up by name at runtime, if any are ever added.
-keepnames class * extends android.app.Activity
-keepnames class * extends android.app.Application
-keepnames class * extends androidx.lifecycle.ViewModel

# Readable stack traces out of a release build: names are kept for the app's own
# classes, but R8 still shrinks and optimises them.
-keepnames class com.ziadev.morpho.** { *; }
-keepattributes SourceFile,LineNumberTable

# Compose, coroutines and AndroidX ship their own consumer rules.
-dontwarn org.jetbrains.annotations.**

# media3 and ExoPlayer are reached through the platform and through reflection in places
# (extractors, renderers, listeners). Keeping their names is cheap next to a crash.
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Coil loads images reflectively through its ImageLoader.
-keep class coil.** { *; }
-dontwarn coil.**

# Kotlin coroutines and Compose keep what they need themselves; these silence the warnings
# the shrinking step prints for optional dependencies the app does not use.
-dontwarn org.jetbrains.annotations.**
