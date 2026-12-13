plugins {
    id("com.android.application")
}

/** The app's version, such as 1.2.3. release-please raises it in version.txt; see the README. */
val appVersion = rootProject.file("version.txt").readText().trim()

android {
    namespace = "io.github.geqiao.adskipper"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.geqiao.adskipper"
        // Android 10. The app's theme needs it.
        minSdk = 29
        targetSdk = 36
        // Android installs an update only if its code is higher: 1.2.3 becomes 10203, which works
        // while minor and patch stay below 100.
        versionCode = appVersion.split('.').map(String::toInt)
            .let { (major, minor, patch) -> major * 10_000 + minor * 100 + patch }
        versionName = appVersion
    }

    signingConfigs {
        // The release key comes from the environment, in the release workflow as on a laptop.
        create("release") {
            System.getenv("RELEASE_KEYSTORE")?.let { storeFile = file(it) }
            storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("RELEASE_KEY_ALIAS")
            keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            // Without the key, a release build stays unsigned instead of failing.
            if (System.getenv("RELEASE_KEYSTORE") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
}
