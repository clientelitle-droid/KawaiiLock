plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val ciVersionCode = providers.environmentVariable("GITHUB_RUN_NUMBER")
    .orNull
    ?.toIntOrNull()
    ?: 2

dependencies {
    testImplementation("junit:junit:4.13.2")
}

android {
    namespace = "com.kawaiilock"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kawaiilock"
        minSdk = 23
        targetSdk = 35
        versionCode = ciVersionCode.coerceAtLeast(2)
        versionName = "0.2.$versionCode"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
