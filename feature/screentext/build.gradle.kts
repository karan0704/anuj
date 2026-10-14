/**
 * Taking text off another app's screen: being the phone's assistant so the
 * power button opens it, drawing the frame over the screen, reading the text
 * inside it, and the list of what was kept.
 *
 * The rules (what counts as inside the frame, what a kept piece is) are in
 * core:domain. This module depends only on those rules and on the shared
 * building blocks in core:ui, never on storage or on another feature.
 */
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.karan.anuj.feature.screentext"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:ui"))
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    /** Reads text off the picture of the screen, on the phone, with the model packed inside the app. */
    implementation(libs.mlkit.text.recognition)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
}
