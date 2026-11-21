import com.github.triplet.gradle.androidpublisher.ReleaseStatus

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.play.publisher)
}

android {
    namespace = "io.github.brigham4210.hobbycards"
    compileSdk = 36

    defaultConfig {
        // Play rejects com.example.*; this ID is permanent once the app is on Play.
        applicationId = "io.github.brigham4210.hobbycards"
        minSdk = 33
        targetSdk = 36
        // CI passes these from the release tag; local builds use the defaults.
        versionCode = System.getenv("HOBBYCARDS_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("HOBBYCARDS_VERSION_NAME") ?: "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release signing key comes from environment variables (set by the GitHub
    // release workflow from repo secrets). Play needs every upload signed with this same
    // upload key. Without them the release build is unsigned.
    val releaseKeystore = System.getenv("HOBBYCARDS_KEYSTORE")
    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storeType = "pkcs12"
                storePassword = System.getenv("HOBBYCARDS_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("HOBBYCARDS_KEY_ALIAS")
                keyPassword = System.getenv("HOBBYCARDS_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 strips unused code (e.g. most of material-icons-extended) and resources.
            isMinifyEnabled = true
            isShrinkResources = true
            if (releaseKeystore != null) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
}

// Uploads to Google Play (./gradlew publishReleaseBundle). Credentials come from the
// ANDROID_PUBLISHER_CREDENTIALS env var (the service account JSON), set by CI.
play {
    track.set("internal")
    defaultToAppBundles.set(true)
    // Play only accepts draft releases until the app has been published once.
    // Switch to COMPLETED after that so uploads roll out to testers automatically.
    releaseStatus.set(ReleaseStatus.DRAFT)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    
    // Add extended icons for QrCodeScanner
    implementation("androidx.compose.material:material-icons-extended")
    
    // Lifecycle and Viewmodel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation(libs.gson)
    
    // QR Code Generation
    implementation("com.google.zxing:core:3.5.3")

    // CameraX
    val camerax_version = "1.4.0"
    implementation("androidx.camera:camera-core:${camerax_version}")
    implementation("androidx.camera:camera-camera2:${camerax_version}")
    implementation("androidx.camera:camera-lifecycle:${camerax_version}")
    implementation("androidx.camera:camera-view:${camerax_version}")

    // Barcode scanning API (unbundled: the model comes from Google Play Services, not the APK)
    implementation("com.google.android.gms:play-services-mlkit-barcode-scanning:18.3.1")

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
