plugins {
    id("damask.android-app")
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(project(":shared:ui"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.cast)
    // Video podcasts (podcast:alternateEnclosure): HLS streams, and the picture in Compose.
    implementation(libs.media3.hls)
    implementation(libs.media3.uiCompose)

    // Layout Inspector, in debug builds only.
    debugImplementation(libs.compose.uiTooling)
}

android {
    defaultConfig {
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    buildFeatures {
        compose = true
    }
}