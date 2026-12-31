import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties()
if (keystorePropsFile.exists()) {
    FileInputStream(keystorePropsFile).use { keystoreProps.load(it) }
}

// Release signing is optional so the project still builds without local secrets.
val releaseStoreFile = keystoreProps.getProperty("storeFile")?.let { rootProject.file(it) }
val hasReleaseKeystore = releaseStoreFile?.exists() == true

android {
    namespace = "com.altomedia.tvtindo"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.altomedia.tvtindo"
        minSdk = 21
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.1"
        // Repo GitHub yang dipakai OTA: tag `vX.Y.Z` + asset `.apk` wajib ada.
        buildConfigField("String", "OTA_REPOSITORY", "\"kdsmedia/TVT2\"")
        // Ditampilkan pada dialog "Versi Build Aplikasi".
        buildConfigField("int", "MIN_SDK", minSdk.toString())
        buildConfigField("int", "TARGET_SDK", targetSdk.toString())
    }

    signingConfigs {
        create("release") {
            if (hasReleaseKeystore) {
                storeFile = releaseStoreFile
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseKeystore) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)

    // DataStore untuk preferensi (Favorit, Wallpaper)
    implementation(libs.androidx.datastore.preferences)

    // Lifecycle dan MVVM
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    // org.json asli untuk unit test; stub di android.jar akan melempar "not mocked".
    testImplementation(libs.org.json)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
