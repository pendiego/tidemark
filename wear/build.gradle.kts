plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

android {
    namespace = "io.github.pendiego.tidemark.wear"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.pendiego.tidemark"
        minSdk = 30
        targetSdk = 36
        versionCode = providers.gradleProperty("tidemarkVersionCode").get().toInt()
        versionName = providers.gradleProperty("tidemarkVersionName").get()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    signingConfigs {
        providers.gradleProperty("tidemarkKeystore").orNull?.let { path ->
            create("tidemark") {
                storeFile = file(path)
                storePassword = providers.gradleProperty("tidemarkKeystorePassword").get()
                keyAlias = "tidemark"
                keyPassword = providers.gradleProperty("tidemarkKeystorePassword").get()
            }
        }
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "1g"
                // Robolectric on Java 17+, see robolectric.org/getting-started
                it.jvmArgs(
                    listOf(
                        "java.lang", "java.io", "java.net", "java.security", "java.text", "java.util", "jdk.internal.access",
                    ).map { pkg -> "--add-opens=java.base/$pkg=ALL-UNNAMED" },
                )
            }
        }
    }

    val sharedDebugReleaseSigning = signingConfigs.findByName("tidemark") ?: signingConfigs.getByName("debug")
    buildTypes {
        debug {
            signingConfig = sharedDebugReleaseSigning
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = sharedDebugReleaseSigning
        }
    }

    androidResources {
        localeFilters += listOf("en", "pt", "pt-rBR")
    }
}

dependencies {
    implementation(project(":brand"))
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.compose.ui:ui-android:1.7.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.concurrent:concurrent-futures:1.1.0")
    implementation("androidx.wear.tiles:tiles:1.4.1")
    implementation("androidx.wear.protolayout:protolayout:1.2.1")
    implementation("androidx.wear.compose:compose-foundation:1.4.1")
    implementation("androidx.wear.compose:compose-material3:1.6.2")
    implementation("com.google.android.gms:play-services-wearable:19.0.0")
    implementation("androidx.wear.watchface:watchface-complications-data-source-ktx:1.3.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.56.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.56.0")
    testImplementation("androidx.compose.ui:ui-test-junit4-android:1.9.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.9.0")
}

roborazzi {
    outputDir.set(file("src/test/screenshots"))
}
