plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.anwalpay.sdk.example"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.anwalpay.sdk.example"
        minSdk = 24
        targetSdk = 35
        // Codemagic passes -PversionCode / -PversionName so each Firebase build is a new version.
        // A blank or missing property falls back to the defaults instead of failing.
        versionCode = (project.findProperty("versionCode") as String?)?.trim()?.toIntOrNull() ?: 1
        versionName = (project.findProperty("versionName") as String?)?.trim()?.takeIf { it.isNotEmpty() } ?: "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            // Exclude x86/x86_64 (emulator-only) from production releases
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        // Samsung Pay. The service ID and this app's package/signature must be
        // registered on the Samsung Pay Developers portal. Override with
        // -PSPAY_SERVICE_ID=... if this app uses a different service.
        manifestPlaceholders["spayServiceId"] =
            (project.findProperty("SPAY_SERVICE_ID") as String?) ?: "4a9e8d5d95dc4cb79f5264"
    }

    signingConfigs {
         create("release") {
            storeFile = file("../keystore.jks")
            storePassword = "123456"
            keyAlias = "amwal_key"
            keyPassword = "123456"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
        create("profile") {
            initWith(buildTypes.getByName("debug"))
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

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation ("com.amwal-pay:amwal_sdk:+")
    
    // Flutter embedding for custom FlutterActivity (same version as SDK)
    implementation("io.flutter:flutter_embedding_release:1.0.0-e672b006cb34c921db85b8e2f482ed3144a4574b")

    implementation(libs.okhttp)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}