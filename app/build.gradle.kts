plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// One build number for every APK, so build N+1 installs over build N.
val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

// The upload keystore is never in the repo: CI decodes it from a secret into a temp
// file and points KEYSTORE_PATH at it. Without it the build falls back to the debug key.
val keyStorePath = System.getenv("KEYSTORE_PATH")
val keyStoreFile = keyStorePath?.let { file(it) }
val useUploadKey = keyStoreFile != null && keyStoreFile.exists()

android {
    namespace = "com.ragab.scannerphoto"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ragab.scannerphoto"
        minSdk = 24
        targetSdk = 36
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"
        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        if (useUploadKey) {
            create("upload") {
                storeFile = keyStoreFile
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS") ?: "scanner"
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            if (useUploadKey) signingConfig = signingConfigs.getByName("upload")
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (useUploadKey) signingConfig = signingConfigs.getByName("upload")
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

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    // registerForActivityResult needs Fragment 1.3.0+ (lint InvalidFragmentVersionForActivityResult)
    implementation("androidx.fragment:fragment:1.8.5")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation(platform("androidx.compose:compose-bom:2025.09.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.camera:camera-core:1.4.2")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("com.google.android.ump:user-messaging-platform:3.2.0")
    // CameraX's CameraControl.enableTorch returns a ListenableFuture; AdMob pulls in an
    // empty listenablefuture placeholder, so Guava supplies the real interface.
    implementation("com.google.guava:guava:32.1.3-android")
    debugImplementation("androidx.compose.ui:ui-tooling")
}

// The unit tests gate the build: a broken detector or output maths fails the APK, not Ali's phone.
tasks.matching { it.name == "assembleDebug" || it.name == "bundleRelease" }.configureEach {
    dependsOn("testDebugUnitTest")
}

// Show the detector's own gate table in the CI log, so a failing fixture explains itself.
tasks.withType<Test>().configureEach {
    testLogging { showStandardStreams = true }
}
