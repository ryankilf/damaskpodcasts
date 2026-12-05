package uk.co.kilfeder.damask.gradle

import org.gradle.api.GradleException
import org.gradle.api.Project

/**
 * The app's name and version, from gradle.properties: one place for every platform. The version
 * is Google Play's: [versionName] is what people see, [versionCode] the build number Play needs
 * to rise with every upload. Desktop, iOS and the user agent follow them.
 */
class AppIdentity(val name: String, val versionName: String, val versionCode: Int) {
    init {
        if (!SEMANTIC.matches(versionName)) {
            throw GradleException("damask.versionName must be MAJOR.MINOR.PATCH (desktop installers need it), not $versionName.")
        }
        if (versionCode !in 1..PLAY_MAX_VERSION_CODE) {
            throw GradleException("damask.versionCode must be 1 to $PLAY_MAX_VERSION_CODE (Google Play's limit), not $versionCode.")
        }
    }

    private companion object {
        /** MAJOR.MINOR.PATCH; macOS packages also need MAJOR above 0. */
        val SEMANTIC = Regex("""[1-9][0-9]*\.[0-9]+\.[0-9]+""")

        /** The largest versionCode Google Play accepts. */
        const val PLAY_MAX_VERSION_CODE = 2_100_000_000
    }
}

val Project.appIdentity: AppIdentity
    get() = AppIdentity(
        name = providers.gradleProperty("damask.name").get(),
        versionName = providers.gradleProperty("damask.versionName").get(),
        versionCode = providers.gradleProperty("damask.versionCode").get().toInt(),
    )
