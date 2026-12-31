import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val secrets =
    Properties().apply {
        rootProject.file(".env").takeIf { it.exists() }?.inputStream()?.use(::load)
    }

fun secret(name: String): String = (System.getenv(name) ?: secrets.getProperty(name)).orEmpty()

val releasing = gradle.startParameter.taskNames.any { it.contains("Release") }
val configKeys =
    listOf(
        "FIREBASE_API_KEY",
        "FIREBASE_APP_ID",
        "FIREBASE_PROJECT_ID",
        "FIREBASE_SENDER_ID",
        "CLOUDINARY_CLOUD_NAME",
        "CLOUDINARY_UPLOAD_PRESET",
        "CLOUDINARY_LEAVE_PRESET",
    )

if (releasing) {
    val missing = configKeys.filter { secret(it).isBlank() }
    require(missing.isEmpty()) { "Konfigurasi rilis belum diisi: ${missing.joinToString()}" }
}

android {
    namespace = "com.janaka.presensi"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "com.janaka.presensi"
        minSdk = 26
        targetSdk = 37
        versionName = libs.versions.version.name.get()
        versionCode = libs.versions.version.code.get().toInt()
        testInstrumentationRunner = "com.janaka.presensi.WalkRunner"
        configKeys.forEach { buildConfigField("String", it, "\"${secret(it)}\"") }
        // Presensi menolak emulator, jadi hanya ABI ponsel yang dikemas.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // Play Store melarang aplikasi memasang pembaruannya sendiri, jadi izinnya hanya ada pada
    // varian github.
    flavorDimensions += "saluran"
    productFlavors {
        create("github") {
            dimension = "saluran"
            isDefault = true
            buildConfigField("String", "UPDATE_REPO", "\"brodans/janaka-mobile\"")
        }
        create("play") {
            dimension = "saluran"
            buildConfigField("String", "UPDATE_REPO", "\"\"")
        }
    }

    signingConfigs {
        create("release") {
            // Pemasang bawaan sebagian merek HP masih memeriksa skema lama.
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
            secret("KEYSTORE_FILE")
                .takeIf { it.isNotBlank() }
                ?.let {
                    storeFile = rootProject.file(it)
                    storePassword = secret("KEYSTORE_PASSWORD")
                    keyAlias = secret("KEY_ALIAS")
                    keyPassword = secret("KEYSTORE_PASSWORD")
                }
        }
    }

    buildTypes {
        // Uji layar berjalan di emulator x86_64.
        debug { ndk { abiFilters += "x86_64" } }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging {
        resources.excludes +=
            setOf("META-INF/{AL2.0,LGPL2.1}", "META-INF/*.version", "DebugProbesKt.bin")
    }
    lint { checkReleaseBuilds = false }
}

dependencies {
    implementation(projects.composeApp)
    implementation(projects.core.data)
    implementation(libs.compose.runtime)
    implementation(libs.compose.ui)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.core.ktx)
    implementation(libs.splashscreen)
    implementation(libs.work.runtime)
    implementation(libs.koin.android)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.coil.compose)
    implementation(libs.coil.okhttp)
    implementation(libs.okhttp)
    implementation(libs.coroutines.core)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.junit)
    androidTestImplementation(libs.test.uiautomator)
}
