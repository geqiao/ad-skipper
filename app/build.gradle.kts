plugins {
    id("com.android.application")
}

android {
    namespace = "io.github.geqiao.adskipper"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.geqiao.adskipper"
        // Android 10. The app's theme needs it.
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
}
