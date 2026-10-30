plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
	val properties = com.android.build.gradle.internal.cxx.configure.gradleLocalProperties(rootDir, providers)

    signingConfigs {
        create("release") {
            val storeFilePath = properties.getProperty("RELEASE_STORE_FILE") ?: ""
            storeFile = if (storeFilePath.isNotEmpty()) file(storeFilePath) else null

            storePassword = properties.getProperty("RELEASE_STORE_PASSWORD") ?: ""
            keyAlias = properties.getProperty("RELEASE_KEY_ALIAS") ?: ""
            keyPassword = properties.getProperty("RELEASE_KEY_PASSWORD") ?: ""
        }
    }
    namespace = "com.ivandev.compactpdf"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.ivandev.compactpdf"
        minSdk = 35  // 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro"
            )
            optimization {
                enable = true
            }
            buildConfigField("boolean", "DEBUG", "false")
        }
        debug {
            isDebuggable = true
            isMinifyEnabled = false
            isShrinkResources = false
            optimization {
                enable = false
            }
            buildConfigField("boolean", "DEBUG", "true")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    //implementation(libs.androidx.compose.foundation)
    //implementation(libs.androidx.compose.foundation.layout)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.compose.material.icons.extended)
    //implementation("com.github.mhiew:android-pdf-viewer:3.2.0-beta.3") {
    //    exclude(group = "com.github.mhiew", module = "pdfium-android")
    //}
    //implementation(files("libs/PdfiumAndroid-2.0.2-release.aar"))  // https://github.com/ynkfish/PdfiumAndroid
    //implementation("io.legere:pdfiumandroid:2.0.3")
    implementation("io.github.oothp:android-pdf-viewer:3.2.0-beta06")
    //implementation("io.github.ahmerafzal1:ahmer-pdfviewer:2.0.1")
    //implementation("io.github.oothp:pdfium-android:1.9.5-beta01")
    //implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    //implementation("com.itextpdf:itext7-core:9.8.0")
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}