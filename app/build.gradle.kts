plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    id("com.google.gms.google-services")
    kotlin("plugin.serialization") version "1.9.24"
}

android {
    // https://github.com/aj3423/SpamBlocker/issues/184
    dependenciesInfo {
        // Disables dependency metadata when building APKs.
        includeInApk = false
        // Disables dependency metadata when building Android App Bundles.
        includeInBundle = false
    }

    signingConfigs {
        getByName("debug") {
            val ksPassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            if (!ksPassword.isNullOrEmpty()) {
                storeFile = file("../keystore.jks")
                storePassword = ksPassword
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
            }
        }
        create("release") {
            enableV2Signing = false
            enableV3Signing = true

            storeFile = file("../keystore.jks")
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            keyAlias = System.getenv("ANDROID_KEY_ALIAS")
        }
    }
    namespace = "com.scamshield.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.scamshield.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {

        // for github action only
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            signingConfig = signingConfigs.getByName("release")
        }
        create("releaseNoR8") {
            initWith(getByName("release"))
            isMinifyEnabled = false
            isShrinkResources = false
            matchingFallbacks += listOf("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        viewBinding = true
        buildConfig = true
    }

    testOptions {
        packaging {
            resources.excludes.add("META-INF/LICENSE.md")
            resources.excludes.add("META-INF/LICENSE-notice.md")
            jniLibs {
                useLegacyPackaging = true
            }
        }
    }

    // Sideload liblitertlm_jni.so from Downloads/test in Debug.summarize().
    packaging {
        jniLibs {
            excludes += "**/liblitertlm_jni.so"
        }
    }
}

tasks.configureEach {
    if (name.contains("ReleaseNoR8") && name.contains("lintVital", ignoreCase = true)) {
        enabled = false
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}

dependencies {
    implementation(libs.androidx.browser)
    implementation(libs.androidx.runtime)
    // third-party
    implementation(libs.lazycolumnscrollbar) // for scroll bar
    implementation(libs.reorderable) // for reordering Action items with drag & drop

    // google
    implementation(libs.libphonenumber) // for checking whether 33123 and +33123 are the same number
    implementation(libs.geocoder) // geo database from libphonenumber
    implementation(libs.carrier) // carrier database from libphonenumber

    // jetbrains kotlinx
    implementation(libs.serialization.json) // for backup/restore json serialization
    implementation(libs.androidx.work.runtime.ktx) // for WorkManager

    // Firebase (BoM)
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-ai")
    implementation("com.google.firebase:firebase-appcheck-debug")
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")

    // jetpack compose
    implementation(platform(libs.compose.bom)) // auto compose version control
    implementation(libs.compose.activity) // for ComponentActivity
    implementation(libs.compose.material3) // for components like Scaffold, Surface
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.compose.ui)

    // testing
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.mockk)
}
