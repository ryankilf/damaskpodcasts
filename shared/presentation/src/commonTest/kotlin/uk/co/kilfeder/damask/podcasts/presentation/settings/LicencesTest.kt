package uk.co.kilfeder.damask.podcasts.presentation.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class LicencesTest {
    private val report = """
        [
          {"groupId": "io.coil-kt.coil3", "artifactId": "coil", "version": "3.3.0", "name": "coil",
           "spdxLicenses": [{"identifier": "Apache-2.0", "name": "Apache License 2.0",
                             "url": "https://www.apache.org/licenses/LICENSE-2.0"}]},
          {"groupId": "com.google.android.gms", "artifactId": "play-services-cast", "version": "22.3.1",
           "name": "play-services-cast",
           "unknownLicenses": [{"name": "Android Software Development Kit License",
                                "url": "https://developer.android.com/studio/terms.html"}]},
          {"groupId": "androidx.activity", "artifactId": "activity", "version": "1.13.0", "name": "Activity",
           "scm": {"url": "https://cs.android.com/androidx/platform/frameworks/support"}},
          {"groupId": "io.coil-kt.coil3", "artifactId": "coil", "version": "3.3.0", "name": "coil"}
        ]
    """.trimIndent()

    @Test
    fun eachLibraryOnceSortedByNameWithItsLicence() {
        val libraries = parseLicences(report)
        assertEquals(listOf("Activity", "coil", "play-services-cast"), libraries.map { it.name })
        assertEquals("Apache License 2.0", libraries[1].licence)
        assertEquals("https://www.apache.org/licenses/LICENSE-2.0", libraries[1].url)
    }

    @Test
    fun termsLicenseeCantNameStillShow() {
        val cast = parseLicences(report).single { it.name == "play-services-cast" }
        assertEquals("Android Software Development Kit License", cast.licence)
    }

    @Test
    fun withoutALicenceLinkItFallsBackToTheSource() {
        val activity = parseLicences(report).single { it.name == "Activity" }
        assertEquals("https://cs.android.com/androidx/platform/frameworks/support", activity.url)
    }
}
