plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ian.geezlauncher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ian.geezlauncher"
        minSdk = 27
        targetSdk = 34
        versionCode = 10300
        versionName = "1.3"
    }
    // Tanda tangan tetap dari keystore (env diisi oleh GitHub Actions).
    // Tanpa ini Gradle memakai debug.keystore acak milik tiap runner,
    // sehingga setiap build punya tanda tangan berbeda dan gagal menimpa versi terpasang.
    val ksPath = System.getenv("KEYSTORE_PATH")
    val ksFile = ksPath?.let { file(it) }
    val hasKeystore = ksFile != null && ksFile.exists() && ksFile.length() > 0L
    if (hasKeystore) {
        signingConfigs {
            create("ci") {
                storeFile = ksFile
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        debug {
            if (hasKeystore) signingConfig = signingConfigs.getByName("ci")
        }
        release {
            isMinifyEnabled = false
            if (hasKeystore) signingConfig = signingConfigs.getByName("ci")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.viewpager2:viewpager2:1.1.0")
}
