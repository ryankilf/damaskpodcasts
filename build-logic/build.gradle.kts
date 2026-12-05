plugins {
    `kotlin-dsl`
}

dependencies {
    // compileOnly: the root build puts these plugins on the classpath (`apply false`), at the
    // catalog's versions; this only needs their API to compile against.
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("kmpLibrary") {
            id = "damask.kmp-library"
            implementationClass = "uk.co.kilfeder.damask.gradle.KmpLibraryConventionPlugin"
        }
        register("appIdentity") {
            id = "damask.app-identity"
            implementationClass = "uk.co.kilfeder.damask.gradle.AppIdentityPlugin"
        }
        register("androidApp") {
            id = "damask.android-app"
            implementationClass = "uk.co.kilfeder.damask.gradle.AndroidAppConventionPlugin"
        }
    }
}
