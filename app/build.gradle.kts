plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Versi: GitHub Actions mengirim VERSION_NAME (naik otomatis tiap rilis). Build lokal memakai BASE_VERSION.
// versionCode diturunkan dari versionName (1.5 -> 10500) supaya selalu ikut naik dan konsisten di CI maupun lokal.
val baseVersion = (project.findProperty("BASE_VERSION") as String?) ?: "1.4"
val appVersion = System.getenv("VERSION_NAME")?.takeIf { it.isNotBlank() } ?: baseVersion
fun codeOf(v: String): Int {
    val p = v.split(".").map { it.toIntOrNull() ?: 0 }
    return p.getOrElse(0) { 0 } * 10000 + p.getOrElse(1) { 0 } * 100 + p.getOrElse(2) { 0 }
}

android {
    namespace = "com.ian.geezlauncher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ian.geezlauncher"
        minSdk = 27
        targetSdk = 34
        versionCode = codeOf(appVersion)
        versionName = appVersion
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
