// ViewModels, UiState, intents, navigation state. NO Compose dependency: this is the layer a
// future SwiftUI app consumes exactly as Compose does. Enforced by `verifyNoComposeDependency`
// (root build) and Konsist (:architecture-tests).
plugins {
    id("damask.kmp-library")
}

kotlin {
    android {
        withHostTest {}
    }
    sourceSets {
        commonMain.dependencies {
            // `implementation`, not `api`: :shared:ui must not see :shared:core types.
            implementation(projects.shared.core)
            api(libs.androidx.lifecycle.viewmodel)
            api(libs.kotlinx.coroutinesCore)
            implementation(libs.kotlinx.datetime)
            implementation(libs.sqldelight.coroutines)
            implementation(libs.ktor.client.core)
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutinesTest)
        }
        jvmTest.dependencies {
            implementation(libs.sqldelight.sqliteDriver)
            implementation(libs.ktor.client.mock)
        }
    }
}
