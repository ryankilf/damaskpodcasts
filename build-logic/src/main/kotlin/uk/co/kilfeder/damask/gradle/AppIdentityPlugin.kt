package uk.co.kilfeder.damask.gradle

import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Applied by the root build. Xcode reads iOS's version from Config.xcconfig, not Gradle, so
 * `verifyAppIdentity` (part of `check`) fails when it differs from Google Play's numbers in
 * gradle.properties. Applying it at the root also lets every module's build script use
 * [appIdentity].
 */
class AppIdentityPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val identity = appIdentity
        val expected = mapOf(
            "MARKETING_VERSION" to identity.versionName,
            "CURRENT_PROJECT_VERSION" to identity.versionCode.toString(),
        )
        val xcconfig = file("iosApp/Configuration/Config.xcconfig")
        val verify = tasks.register("verifyAppIdentity") {
            group = "verification"
            description = "Fails if iOS's version and build number aren't Google Play's (gradle.properties)."
            inputs.file(xcconfig)
            inputs.property("expected", expected)
            doLast {
                val actual = xcconfig.readLines().filter { "=" in it }
                    .associate { it.substringBefore("=").trim() to it.substringAfter("=").trim() }
                val wrong = expected.filter { (key, value) -> actual[key] != value }
                if (wrong.isNotEmpty()) {
                    throw GradleException(
                        "iosApp/Configuration/Config.xcconfig needs " +
                            wrong.entries.joinToString { "${it.key}=${it.value}" } + " (gradle.properties).",
                    )
                }
            }
        }
        tasks.register("check") {
            group = "verification"
            dependsOn(verify)
        }
        Unit
    }
}
