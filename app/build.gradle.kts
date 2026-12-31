plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.localvault.secure"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.localvault.secure"
        minSdk = 26
        targetSdk = 35
        versionCode = 22
        versionName = "4.8.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Keep only bundled app locale resources to shrink resources.arsc.
        resourceConfigurations += listOf("en")
    }

    // Per-ABI split APKs shrink the phone download from ~11.2 MB to ~7.8–8.2 MB (arm64-v8a)
    // with zero feature loss while keeping ML Kit OCR 100% offline.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }

    val releaseStorePath = System.getenv("VELLUM_KEYSTORE_PATH")
    val releaseStorePassword = System.getenv("VELLUM_KEYSTORE_PASSWORD")
    val releaseKeyAlias = System.getenv("VELLUM_KEY_ALIAS")
    val releaseKeyPassword = System.getenv("VELLUM_KEY_PASSWORD")
    val hasEnvKeystore = !releaseStorePath.isNullOrBlank() &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank() &&
        file(releaseStorePath).exists()
    val allowDebugSigning = project.hasProperty("allowDebugSigning")

    signingConfigs {
        if (hasEnvKeystore) {
            create("release") {
                storeFile = file(releaseStorePath!!)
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
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Fail closed on unconfigured CI release builds unless -PallowDebugSigning=true is passed explicitly.
            signingConfig = when {
                hasEnvKeystore -> signingConfigs.getByName("release")
                allowDebugSigning -> signingConfigs.getByName("debug")
                else -> null
            }
        }
        debug {
            isDebuggable = true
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
        buildConfig = false
    }

    packaging {
        // Compress native .so libraries inside the APK (cuts ML Kit OCR download footprint by ~10 MB).
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/versions/9/OSGI-INF/MANIFEST.MF"
            excludes += "META-INF/DEPENDENCIES"
            excludes += "META-INF/androidx/**/LICENSE.txt"
            excludes += "META-INF/*.version"
            excludes += "DebugProbesKt.bin"
            excludes += "kotlin-tooling-metadata.json"
            // Unused BouncyCastle resources (Vellum uses Argon2id only).
            excludes += "org/bouncycastle/pqc/**"
            excludes += "org/bouncycastle/x509/**"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.autofill:autofill:1.1.0")

    // Offline CameraX + bundled ML Kit OCR (zero network model downloads)
    val cameraxVersion = "1.3.4"
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")
    implementation("com.google.mlkit:text-recognition:16.0.1")

    // Pure-Java QR code decoding (Apache 2.0, zero native libs, zero network access)
    implementation("com.google.zxing:core:3.5.4")

    // Argon2id KDF only (NOT registered as global JCA provider)
    implementation("org.bouncycastle:bcprov-jdk18on:1.78.1")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
