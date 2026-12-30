plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val runNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "0").toInt()

// Stable signing comes from CI env (sourced from encrypted GitHub secrets).
// When absent (e.g. local dev), builds fall back to the default debug key.
val signingKeystorePath: String? = System.getenv("SIGNING_KEYSTORE_PATH")
val signingPassword: String? = System.getenv("SIGNING_KEY_PASSWORD")
val hasStableSigning = !signingKeystorePath.isNullOrBlank() && !signingPassword.isNullOrBlank()

android {
    namespace = "com.saurally.callsync"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.saurally.callsync"
        minSdk = 26
        targetSdk = 34
        // versionCode auto-increments with each CI build; versionName shows it.
        versionCode = if (runNumber > 0) runNumber else 1
        versionName = "1.0.$runNumber"
    }

    signingConfigs {
        if (hasStableSigning) {
            create("stable") {
                storeFile = file(signingKeystorePath!!)
                storePassword = signingPassword
                keyAlias = "callsync"
                keyPassword = signingPassword
            }
        }
    }

    buildTypes {
        debug {
            if (hasStableSigning) signingConfig = signingConfigs.getByName("stable")
        }
        release {
            isMinifyEnabled = false
            if (hasStableSigning) signingConfig = signingConfigs.getByName("stable")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
