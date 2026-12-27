import java.io.File

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.themarkkbrandoncollective.flipzy"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.themarkkbrandoncollective.flipzy"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        // Optional real release signing. Set these environment variables in CI secrets:
        // FLIPZY_KEYSTORE_FILE (path to a .jks), FLIPZY_KEYSTORE_PASSWORD, FLIPZY_KEY_ALIAS, FLIPZY_KEY_PASSWORD.
        val keyStorePath = System.getenv("FLIPZY_KEYSTORE_FILE")
        if (!keyStorePath.isNullOrBlank() && File(keyStorePath).exists()) {
            create("release") {
                storeFile = File(keyStorePath)
                storePassword = System.getenv("FLIPZY_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("FLIPZY_KEY_ALIAS")
                keyPassword = System.getenv("FLIPZY_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Until a TMBC release key is provided, sign with the Android debug key so the APK installs by sideload.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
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
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.foundation)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material3.window.size)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.window)
    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.json)
}
