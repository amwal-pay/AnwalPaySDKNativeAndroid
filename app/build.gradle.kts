import java.io.File
import java.util.Properties
import org.gradle.api.GradleException

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("key.properties")
val hasKeyPropertiesFile = keystorePropertiesFile.exists()
if (hasKeyPropertiesFile) {
    keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
}

val cmEnvNames = listOf(
    "CM_KEYSTORE_PATH",
    "CM_KEYSTORE_PASSWORD",
    "CM_KEY_ALIAS",
    "CM_KEY_PASSWORD",
)
val anyCmEnvSet = cmEnvNames.any { !System.getenv(it).isNullOrBlank() }

var releaseStoreFile: File? = null
var releaseStorePassword: String? = null
var releaseKeyAlias: String? = null
var releaseKeyPassword: String? = null
var releaseSigningError: String? = null

if (hasKeyPropertiesFile) {
    val requiredKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    val missingKeys = requiredKeys.filter { keystoreProperties.getProperty(it).isNullOrBlank() }
    if (missingKeys.isNotEmpty()) {
        releaseSigningError =
            "Incomplete release signing configuration in key.properties: missing ${missingKeys.joinToString(", ")}."
    } else {
        val candidateFile = rootProject.file(keystoreProperties.getProperty("storeFile")!!.trim())
        if (!candidateFile.isFile) {
            releaseSigningError =
                "Release signing keystore file configured by storeFile in key.properties does not exist."
        } else {
            releaseStoreFile = candidateFile
            releaseStorePassword = keystoreProperties.getProperty("storePassword")!!.trim()
            releaseKeyAlias = keystoreProperties.getProperty("keyAlias")!!.trim()
            releaseKeyPassword = keystoreProperties.getProperty("keyPassword")!!.trim()
        }
    }
} else if (anyCmEnvSet) {
    val missingVars = cmEnvNames.filter { System.getenv(it).isNullOrBlank() }
    if (missingVars.isNotEmpty()) {
        releaseSigningError =
            "Incomplete CI release signing configuration: missing ${missingVars.joinToString(", ")}."
    } else {
        val candidateFile = rootProject.file(System.getenv("CM_KEYSTORE_PATH")!!.trim())
        if (!candidateFile.isFile) {
            releaseSigningError =
                "Release signing keystore file configured by CM_KEYSTORE_PATH does not exist."
        } else {
            releaseStoreFile = candidateFile
            releaseStorePassword = System.getenv("CM_KEYSTORE_PASSWORD")!!.trim()
            releaseKeyAlias = System.getenv("CM_KEY_ALIAS")!!.trim()
            releaseKeyPassword = System.getenv("CM_KEY_PASSWORD")!!.trim()
        }
    }
}

val hasValidReleaseSigning = releaseStoreFile != null && releaseSigningError == null

val defaultMerchantKey = (
    (project.findProperty("amwalSecureHash") as? String)?.trim()?.takeIf { it.isNotEmpty() }
        ?: System.getenv("AMWAL_SECURE_HASH")?.trim()?.takeIf { it.isNotEmpty() }
        ?: ""
).replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.anwalpay.sdk.example"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.anwalpay.sdk.example"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "AMWAL_SECURE_HASH", "\"$defaultMerchantKey\"")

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
        if (hasValidReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasValidReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else if (releaseSigningError == null) {
                signingConfig = signingConfigs.getByName("debug")
            }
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
        buildConfig = true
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

val signingValidationError = releaseSigningError
if (signingValidationError != null) {
    tasks.matching { it.name == "preReleaseBuild" || it.name == "validateSigningRelease" }.configureEach {
        doFirst {
            throw GradleException(signingValidationError)
        }
    }
}
