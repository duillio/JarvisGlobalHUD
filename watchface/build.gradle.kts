plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.duillio.jarvisglobalhud.watchface"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.duillio.jarvisglobalhud.watchface"
        minSdk = 34
        targetSdk = 35
        versionCode = 3
        versionName = "1.0.2"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
        }
        debug {
            isMinifyEnabled = false
        }
    }

    androidResources {
        noCompress += listOf("png", "xml")
    }
}
