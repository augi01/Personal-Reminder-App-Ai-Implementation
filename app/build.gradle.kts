plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.augi.kyutreminder"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.augi.kyutreminder"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    // Placeholder icon set for Checkpoint 1. Final design uses Lucide style icons.
    implementation(libs.androidx.compose.material.icons.extended)
    // Used directly for the clock tick and toast timer, so declare it here
    // instead of relying on another library bringing it in.
    implementation(libs.kotlinx.coroutines.android)
    // Local database for reminders. Room is the standard
    // Android way, KSP generates the database code at build time.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    // Background sync every 15 minutes, even when the app is closed.
    implementation(libs.androidx.work.runtime.ktx)
    // Google sign in and calendar authorization. The app
    // signs into my personal account and reads the Kyut
    // Reminders calendar straight from Google.
    implementation(libs.play.services.auth)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
