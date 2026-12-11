plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
}

val isBuildingBundle = gradle.startParameter.taskNames.any {
    it.contains("bundle", ignoreCase = true)
}

android {
    namespace = "com.nimavaziri.noto"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nimavaziri.noto"
        minSdk = 26
        targetSdk = 35
        versionCode = 130
        versionName = "1.3.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        // When building AAB bundles, ensure both 64-bit and 32-bit ABIs (+ emulator ABIs) are packaged.
        if (isBuildingBundle) {
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
            }
        }
    }

    flavorDimensions += "connectivity"
    productFlavors {
        create("offline") {
            dimension = "connectivity"
            applicationIdSuffix = ".offline"
            versionNameSuffix = "-offline"
            buildConfigField("boolean", "ONLINE_FEATURES_ENABLED", "false")
            resValue("string", "flavor_label", "Offline")
        }
        create("online") {
            dimension = "connectivity"
            buildConfigField("boolean", "ONLINE_FEATURES_ENABLED", "true")
            resValue("string", "flavor_label", "Online")
        }
    }

    splits {
        abi {
            isEnable = !isBuildingBundle
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
            isUniversalApk = true
        }
    }

    bundle {
        abi {
            enableSplit = true
        }
        language {
            // Keep both Persian (fa) and English (en) bundled so in-app switching works offline
            enableSplit = false
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            // Release artifact left unsigned unless external signing env vars are supplied by owner
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val keystorePath = System.getenv("NOTO_KEYSTORE_PATH")
            if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
                signingConfigs.create("externalRelease") {
                    storeFile = file(keystorePath)
                    storePassword = System.getenv("NOTO_KEYSTORE_PASSWORD")
                    keyAlias = System.getenv("NOTO_KEY_ALIAS")
                    keyPassword = System.getenv("NOTO_KEY_PASSWORD")
                }.also { signingConfig = it }
            } else {
                // Sign installable APKs with standard Android debug key when no private release key is supplied
                signingConfig = signingConfigs.getByName("debug")
            }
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

ksp {
    arg("room.incremental", "true")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // ExoPlayer is used offline for user-downloaded files; the offline merged manifest still has no INTERNET permission.
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.common)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // Strictly isolated to the 'online' product flavor:
    // Offline flavor never links Media3 HTTP playback or Custom Tabs browser helpers.
    "onlineImplementation"(libs.androidx.media3.session)
    "onlineImplementation"(libs.androidx.browser)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
