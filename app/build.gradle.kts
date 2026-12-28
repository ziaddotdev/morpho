import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.ziadev.morpho"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.ziadev.morpho"
        minSdk = 24
        targetSdk = 36
        versionCode = 24
        versionName = "0.2.9"

        ndk {
            // the two ABIs the native build produces
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    signingConfigs {
        // The keystore comes from repository secrets in CI and never lives in the tree.
        // Without it the release variant stays unsigned.
        create("release") {
            val path = System.getenv("MORPHO_KEYSTORE_PATH")
            if (path != null && file(path).exists()) {
                storeFile = file(path)
                storePassword = System.getenv("MORPHO_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("MORPHO_KEY_ALIAS")
                keyPassword = System.getenv("MORPHO_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 off on purpose, not forgotten: nobody can run the release build on a
            // device yet, so there is no way to prove minification is safe. The keep rules
            // in proguard-rules.pro stay in the tree ready for when it goes back on.
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = if (System.getenv("MORPHO_KEYSTORE_PATH") != null) {
                signingConfigs.getByName("release")
            } else {
                null
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // AGP 9 compiles Kotlin itself; the target lives on the Kotlin extension now.
    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        // The ffmpeg and ffprobe binaries ship as lib*.so and must be extracted
        // to the native library directory so the app can execute them.
        jniLibs {
            useLegacyPackaging = true
        }
    }

    androidResources {
        // keep the bundled OFL fonts byte-identical
        noCompress += listOf("ttf", "otf")
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.documentfile:documentfile:1.0.1")
    // The same player stack LOADERS uses for its in-app player.
    implementation("androidx.media3:media3-exoplayer:1.11.2")
    implementation("androidx.media3:media3-ui:1.11.2")
    // LOADERS' player shows thumbnails with Coil; the ported code calls it directly.
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
