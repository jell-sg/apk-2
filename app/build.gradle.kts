plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    buildFeatures {
        aidl = true
    }
    namespace = "com.zipbuddy.extractor"
    compileSdk = 36
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        applicationId = "com.zipbuddy.extractor"
        minSdk = 26
        targetSdk = 36
        versionCode = 16
        versionName = "2.1.1"
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    implementation("androidx.documentfile:documentfile:1.0.1")
}
