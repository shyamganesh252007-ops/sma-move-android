
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.smamove.android"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.smamove.android"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Default development URL: Android Emulator
        buildConfigField(
            "String",
            "API_BASE_URL",
            "\"http://10.0.2.2/sma-move-backend/api/\""
        )
        buildConfigField(
            "String",
            "EMULATOR_API_BASE_URL",
            "\"http://10.0.2.2/sma-move-backend/api/\""
        )
    }

    buildTypes {
        debug {
            // Physical OnePlus connected to SIMATS Wi-Fi (Lab PC: 172.23.52.48)
            buildConfigField(
                "String",
                "API_BASE_URL",
                "\"http://172.23.52.48/sma-move-backend/api/\""
            )
            buildConfigField(
                "String",
                "EMULATOR_API_BASE_URL",
                "\"http://10.0.2.2/sma-move-backend/api/\""
            )
        }

        release {
            // Production URL — unchanged
            buildConfigField(
                "String",
                "API_BASE_URL",
                "\"https://api.smamove.org/api/\""
            )
            buildConfigField(
                "String",
                "EMULATOR_API_BASE_URL",
                "\"https://api.smamove.org/api/\""
            )

            optimization {
                enable = true
                packageScope = setOf(
                    "androidx.**",
                    "kotlin.**",
                    "kotlinx.**"
                )
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        noCompress += "task"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.runtime)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Android biometric authentication
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment.ktx)

    // Networking & Serialization
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp.core)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

    // Keystore-backed secure storage
    implementation(libs.androidx.security.crypto)

    // CameraX
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // MediaPipe Tasks Vision
    implementation(libs.mediapipe.tasks.vision)

    // Google ML Kit Text Recognition (on-device Latin script)
    implementation(libs.mlkit.text.recognition)

    // Unit testing
    testImplementation(libs.junit)
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")

    // Instrumentation testing
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
