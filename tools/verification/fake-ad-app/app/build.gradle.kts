plugins {
    id("com.android.application")
}

android {
    namespace = "com.mimiduku.verification.fakead"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mimiduku.verification.fakead"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
