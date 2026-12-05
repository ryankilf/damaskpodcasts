package uk.co.kilfeder.damask.gradle

import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/** Settings every module shares, once. SDK levels come from the version catalog. */
object DamaskBuild {
    /** The package every module's namespace starts with. */
    const val PACKAGE = "uk.co.kilfeder.damask.podcasts"

    /** Bytecode level for Android and the JVM (Android 12, minSdk 31, runs Java 11). */
    val jvmTarget = JvmTarget.JVM_11
    val javaVersion: JavaVersion = JavaVersion.VERSION_11
}

/** An `android-*` version from the catalog, as an Int. */
internal fun Project.sdk(name: String): Int =
    extensions.getByType<VersionCatalogsExtension>().named("libs")
        .findVersion("android-$name").get().requiredVersion.toInt()
