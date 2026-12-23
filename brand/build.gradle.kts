plugins {
    id("com.android.library")
}

android {
    namespace = "io.github.pendiego.tidemark.brand"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
