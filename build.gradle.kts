plugins {
    // The same toolchain LOADERS builds with: AGP 9.5.3 carries Kotlin support itself, so
    // there is no separate kotlin-android plugin to version.
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
}
