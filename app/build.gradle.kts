plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val buildNumber = providers.gradleProperty("buildNumber").orNull?.toInt() ?: 5
val releaseKey = System.getenv("LOCKVOCAB_KEYSTORE")
val separateInstall = providers.gradleProperty("separateInstall").orNull == "true"

android {
    namespace = "com.lockvocab.enzh"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.lockvocab.enzh"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "4.0.$buildNumber"
    }
    signingConfigs {
        if (releaseKey != null) {
            create("distribution") {
                storeFile = file(releaseKey)
                storePassword = System.getenv("LOCKVOCAB_PASSWORD")
                keyAlias = System.getenv("LOCKVOCAB_ALIAS") ?: "lockvocab"
                keyPassword = System.getenv("LOCKVOCAB_KEY_PASSWORD") ?: storePassword
            }
        }
    }
    // Keep the GitHub APK installer and its tests out of the store distribution.
    sourceSets {
        getByName("debug").java.srcDir("src/direct/java")
        getByName("release").java.srcDir("src/direct/java")
        getByName("testDebug").java.srcDir("src/testDirect/java")
        getByName("testRelease").java.srcDir("src/testDirect/java")
    }
    buildTypes {
        create("store") {
            applicationIdSuffix = ".glass"
            matchingFallbacks += "release"
        }
        debug {
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-preview"
        }
        release {
            if (separateInstall) applicationIdSuffix = ".glass"
            if (releaseKey != null) signingConfig = signingConfigs.getByName("distribution")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    androidResources { noCompress += "vpack" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.google.code.gson:gson:2.11.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}

// Robolectric closes Android asset file descriptors through java.io on the test JVM.
tasks.withType<Test>().configureEach {
    jvmArgs("--add-opens=java.base/java.io=ALL-UNNAMED")
}
