package uk.co.kilfeder.damask.gradle

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

/**
 * A shared module (core, presentation, ui): Kotlin Multiplatform for iOS, the JVM (desktop) and
 * Android (with nonAndroid and jvmAndAndroid source sets for code two of them share), its namespace `uk.co.kilfeder.damask.podcasts.<module>`, host tests on. The module
 * adds only what's its own (dependencies; ui's framework and resources).
 */
class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        pluginManager.apply("com.android.kotlin.multiplatform.library")
        extensions.configure<KotlinMultiplatformExtension> {
            // Two groups beyond the default, so code two platforms share is written once:
            // nonAndroid (desktop and iOS: no Android APIs, Skiko draws) and jvmAndAndroid (java.io).
            @OptIn(ExperimentalKotlinGradlePluginApi::class)
            applyDefaultHierarchyTemplate {
                common {
                    group("nonAndroid") {
                        withJvm()
                        group("ios")
                    }
                    group("jvmAndAndroid") {
                        withJvm()
                        withCompilations { it.platformType == KotlinPlatformType.androidJvm }
                    }
                }
            }
            iosArm64()
            iosSimulatorArm64()
            jvm()
            (this as ExtensionAware).extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
                namespace = "${DamaskBuild.PACKAGE}.${project.name}"
                compileSdk = sdk("compileSdk")
                minSdk = sdk("minSdk")
                compilerOptions { jvmTarget.set(DamaskBuild.jvmTarget) }
            }
        }
    }
}
