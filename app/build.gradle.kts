plugins {
    id("com.android.application") version "9.5.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
}

android {
    namespace = "dev.glisscall"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "dev.glisscall"
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        buildConfigField("boolean", "DEMO_ALLOWED", "false")
    }

    buildTypes {
        debug {
            buildConfigField("boolean", "DEMO_ALLOWED", "true")
        }
        release {
            optimization {
                enable = true
            }
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }
}

dependencies {
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("dev.gliss:glissui:0.1.0")
}
