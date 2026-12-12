plugins {
    id("com.android.application")
}

android {
    namespace = "app.adskipper"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.adskipper"
        // Android 10. The app's theme needs it.
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
}
