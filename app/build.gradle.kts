import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.chaquo.python")
}

// Paths that differ per machine are read from local.properties, which is not committed.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

// A release is signed with a key that is kept outside the project. local.properties names the file that holds it
// (signing.properties=/path/to/file with storeFile, storePassword, keyAlias and keyPassword). Without it,
// assembleRelease produces an unsigned APK.
val signingFile = localProperties.getProperty("signing.properties")?.let { file(it) }?.takeIf { it.exists() }
val signingProperties = Properties().apply { signingFile?.inputStream()?.use { load(it) } }

android {
    namespace = "app.dreamesimple"
    compileSdk = 34

    defaultConfig {
        applicationId = "app.dreamesimple"
        // 26 is Android 8.0; it lets the launcher icon be an adaptive one without extra files.
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "0.2.0"

        ndk {
            // Python 3.12 on Chaquopy has no 32-bit build, so this app needs a 64-bit phone (every phone from the last years).
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        if (signingFile != null) {
            create("release") {
                storeFile = file(signingProperties.getProperty("storeFile"))
                storePassword = signingProperties.getProperty("storePassword")
                keyAlias = signingProperties.getProperty("keyAlias")
                keyPassword = signingProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (signingFile != null) signingConfig = signingConfigs.getByName("release")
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
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Pass the folder for the preview images on to the tests, if one was given.
                it.systemProperty("screenshots.dir", System.getProperty("screenshots.dir") ?: "")
            }
        }
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

chaquopy {
    defaultConfig {
        version = "3.12"
        buildPython(localProperties.getProperty("python.build") ?: "python3")
        pip {
            // Versions are pinned to the ones that have Android builds on Chaquopy's package index.
            install("requests")
            install("certifi")
            install("paho-mqtt<2")
            install("pycryptodome==3.21.0")
            install("cryptography==42.0.8")
            install("pyOpenSSL==24.2.1")
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.2")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    // Used only to draw the screens on the computer and look at them (see ScreenshotTest).
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test:core-ktx:1.6.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
