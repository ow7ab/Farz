plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.farz.smartorganizer"
    compileSdk = 35

    val defaultVersionCode = 2
    val defaultVersionName = "1.1.0"
    val ciVersionCode = System.getenv("FARZ_VERSION_CODE")?.toIntOrNull()?.takeIf { it > 0 }
    val ciVersionName = System.getenv("FARZ_VERSION_NAME")?.takeIf { it.isNotBlank() }

    defaultConfig {
        // Frozen permanently: Android ties app data and in-place updates to this exact ID.
        applicationId = "com.farz.smartorganizer"
        minSdk = 26
        targetSdk = 35
        versionCode = ciVersionCode ?: defaultVersionCode
        versionName = ciVersionName ?: defaultVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    androidResources {
        localeFilters += listOf("ar", "en")
    }

    val releaseStorePath = System.getenv("FARZ_KEYSTORE_PATH")
    val releaseStorePassword = System.getenv("FARZ_KEYSTORE_PASSWORD")
    val releaseKeyAlias = System.getenv("FARZ_KEY_ALIAS")
    val releaseKeyPassword = System.getenv("FARZ_KEY_PASSWORD")
    val resolvedReleaseKeystore = releaseStorePath?.takeIf { it.isNotBlank() }?.let { file(it) }
    val hasReleaseSigning = resolvedReleaseKeystore != null &&
        resolvedReleaseKeystore.exists() &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank()

    // Optional persistent signing for CI debug/preview builds so consecutive debug APKs
    // update in-place without forcing uninstall (falls back to local ~/.android/debug.keystore).
    val debugStorePath = System.getenv("FARZ_DEBUG_KEYSTORE_PATH")
    val debugStorePassword = System.getenv("FARZ_DEBUG_KEYSTORE_PASSWORD")
    val debugKeyAlias = System.getenv("FARZ_DEBUG_KEY_ALIAS")
    val debugKeyPassword = System.getenv("FARZ_DEBUG_KEY_PASSWORD")
    val resolvedDebugKeystore = debugStorePath?.takeIf { it.isNotBlank() }?.let { file(it) }
    val hasDebugSigning = resolvedDebugKeystore != null &&
        resolvedDebugKeystore.exists() &&
        !debugStorePassword.isNullOrBlank() &&
        !debugKeyAlias.isNullOrBlank() &&
        !debugKeyPassword.isNullOrBlank()

    signingConfigs {
        if (hasReleaseSigning && resolvedReleaseKeystore != null) {
            create("release") {
                storeFile = resolvedReleaseKeystore
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
        if (hasDebugSigning && resolvedDebugKeystore != null) {
            create("ciDebug") {
                storeFile = resolvedDebugKeystore
                storePassword = debugStorePassword
                keyAlias = debugKeyAlias
                keyPassword = debugKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
            if (hasDebugSigning) {
                signingConfig = signingConfigs.getByName("ciDebug")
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

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    // Room Database + Migrations
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.paging)
    ksp(libs.androidx.room.compiler)

    // Hilt DI
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // Background Processing & Preferences
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.exifinterface)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Image loading & On-Device OCR
    implementation(libs.coil.compose)
    implementation(libs.mlkit.text.recognition)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.room.testing)
    debugImplementation(libs.androidx.ui.tooling)
}
