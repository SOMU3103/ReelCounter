plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.somu.reelcounter"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.somu.reelcounter"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

// same key on every build, so updates install over the old app
android.signingConfigs.getByName("debug") {
    val key = file("signing.keystore")
    if (key.exists()) {
        storeFile = key
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
    }
}
