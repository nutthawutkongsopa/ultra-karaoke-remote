plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.nutthawutkongsopa.ultrakaraoke"
    compileSdk = 36
    defaultConfig {
        applicationId = "io.github.nutthawutkongsopa.ultrakaraoke"
        minSdk = 26
        targetSdk = 36
        versionName = "0.5.1"
        versionCode = versionName!!.split(".").fold(0) { n, p -> n * 1000 + p.toInt() } // an update must have a higher one
    }
    // the release key is only on the maintainer's computer (~/.gradle/gradle.properties); without it, the debug key
    val store = providers.gradleProperty("ULTRAKARAOKE_STORE_FILE").orNull
    if (store != null) signingConfigs.create("release") {
        storeFile = file(store)
        storePassword = providers.gradleProperty("ULTRAKARAOKE_STORE_PASSWORD").get()
        keyAlias = "ultrakaraoke"
        keyPassword = storePassword
    }
    buildTypes {
        release {
            isMinifyEnabled = true // drops the unused thousands of material icons
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName(if (store != null) "release" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") // android's org.json is a stub in unit tests
}
