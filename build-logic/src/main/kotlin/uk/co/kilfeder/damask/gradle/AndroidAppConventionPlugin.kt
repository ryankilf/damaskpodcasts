package uk.co.kilfeder.damask.gradle

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

/** The Android app: its id, name, version, SDK levels and bytecode level, from the same places as the rest. */
class AndroidAppConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        extensions.configure<ApplicationExtension> {
            namespace = DamaskBuild.PACKAGE
            compileSdk = sdk("compileSdk")
            defaultConfig {
                applicationId = DamaskBuild.PACKAGE
                minSdk = sdk("minSdk")
                targetSdk = sdk("targetSdk")
                versionCode = appIdentity.versionCode
                versionName = appIdentity.versionName
                // The launcher's label: the app's one name.
                resValue("string", "app_name", appIdentity.name)
            }
            buildFeatures.resValues = true
            compileOptions {
                sourceCompatibility = DamaskBuild.javaVersion
                targetCompatibility = DamaskBuild.javaVersion
            }
        }
        tasks.withType<KotlinJvmCompile>().configureEach {
            compilerOptions.jvmTarget.set(DamaskBuild.jvmTarget)
        }
    }
}
