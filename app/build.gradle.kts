plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.karan.anuj"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        /** Assumption pending confirmation: the package id has not been chosen by the developer yet. */
        applicationId = "com.karan.anuj"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"

        /** The last day a test copy opens; empty for a build that never ends. See gradle.properties. */
        buildConfigField(
            "String",
            "TEST_COPY_LAST_DAY",
            "\"${providers.gradleProperty("anuj.testCopyLastDay").getOrElse("")}\"",
        )

        /** The fingerprint of the key a test copy is signed with; empty for a build that is not one. See gradle.properties. */
        buildConfigField(
            "String",
            "TEST_COPY_SIGNED_BY",
            "\"${providers.gradleProperty("anuj.testCopySignedBy").getOrElse("")}\"",
        )

        /** Native code is only packed for the chip types named in gradle.properties. */
        ndk {
            abiFilters += providers.gradleProperty("anuj.abis").getOrElse("arm64-v8a").split(",").map { it.trim() }
        }
    }

    /**
     * Two editions of the same code. "full" is the developer's own copy with
     * every screen and permission, and keeps the package id so it installs
     * over the copy already on the phone. "play" is the store edition: only
     * the screens meant for everyone, and a manifest without the permissions
     * of the screens left out (see src/play/AndroidManifest.xml).
     */
    flavorDimensions += "edition"
    productFlavors {
        create("full") {
            dimension = "edition"
            buildConfigField("boolean", "PLAY_EDITION", "false")
        }
        create("play") {
            dimension = "edition"
            applicationIdSuffix = ".play"
            versionNameSuffix = "-play"
            buildConfigField("boolean", "PLAY_EDITION", "true")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }

        /**
         * The small build for the developer to use day to day: shrunk and
         * optimised exactly as the release build is, and not debuggable.
         * It is signed with the debug key on purpose, so that it installs
         * over the copy already on the phone and keeps its data. It is not
         * the build for a store, which must be signed with a key only the
         * developer holds.
         */
        create("slim") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    /** The app's own test drives the real screens on the computer with Robolectric, which needs the Android resources. */
    testOptions {
        unitTests.isIncludeAndroidResources = true
        /** The walk-through opens nearly every screen in one run; the stock half a gigabyte is not enough for it. */
        unitTests.all { it.maxHeapSize = "2g" }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:security"))
    implementation(project(":core:ui"))
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(project(":core:backup"))
    implementation(project(":feature:task"))
    implementation(project(":feature:reminder"))
    implementation(project(":feature:voice"))
    implementation(project(":feature:place"))
    implementation(project(":feature:screentext"))
    implementation(project(":feature:phoneuse"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    /** For reading the phone's step count now and then while the app is closed, and the one number that needs remembering between readings. */
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    /** Draws the SVG files the user adds as background pictures; it works offline and runs no script. */
    implementation("com.caverock:androidsvg-aar:1.4")

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.room.runtime)
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)
}
