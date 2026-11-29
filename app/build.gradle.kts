plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Di GitHub Actions nomor build naik otomatis, jadi tiap APK baru bisa menimpa yang lama.
val runNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
    namespace = "com.example.autoreject"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.autoreject"
        minSdk = 28
        targetSdk = 34
        versionCode = runNumber
        versionName = "1.$runNumber"
    }

    // Kunci tanda tangan tetap (bukan kunci acak per build) supaya APK baru
    // bisa dipasang menimpa versi lama tanpa uninstall.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
