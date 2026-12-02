plugins {
    id("com.android.application") version "8.9.2"
}

android {
    namespace = "org.steamback.helper"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.steamback.helper"
        minSdk = 33
        targetSdk = 35
        versionCode = 5
        versionName = "0.5.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        release {
            // CI compares the signed payload against a build in a separate checkout.
            vcsInfo.include = false
        }
    }
}
