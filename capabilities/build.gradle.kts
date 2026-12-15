plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "ai.ember.embodiment.capabilities"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {

    api(project(":core:bridge"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android) // Dispatchers.Main for CameraX / SpeechRecognizer / TTS
    // CameraX (Capability Integrator addition; runs fully on-device, no network). Versions pinned here because
    // gradle/libs.versions.toml belongs to Android Architect — move them there if preferred.
    implementation("androidx.camera:camera-core:1.4.0")
    implementation("androidx.camera:camera-camera2:1.4.0")
    implementation("androidx.camera:camera-lifecycle:1.4.0")
    implementation("androidx.lifecycle:lifecycle-common:2.8.7")
    testImplementation(libs.junit)
}
