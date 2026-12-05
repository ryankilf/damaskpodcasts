package uk.co.kilfeder.damask.podcasts.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Android app's XML themes (splash, the car's accent) can't read Compose colours, so
 * androidApp's colors.xml repeats a few of them. This keeps those copies equal to the theme.
 */
class AndroidColoursTest {
    // Gradle runs tests from the module's directory.
    private val res = File("../../androidApp/src/main/res")

    private fun colours(folder: String): Map<String, String> =
        Regex("""<color name="(\w+)">#(\w+)</color>""")
            .findAll(File(res, "$folder/colors.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2].uppercase() }

    private fun hex(colour: Color) = "%06X".format(colour.toArgb() and 0xFFFFFF)

    @Test
    fun androidColoursMatchTheTheme() {
        val light = colours("values")
        val dark = colours("values-night")
        assertEquals(hex(DamaskLightColors.surface), light["splash_background"], "splash_background")
        assertEquals(hex(DamaskDarkColors.surface), dark["splash_background"], "night splash_background")
        assertEquals(hex(DamaskLightColors.primary), light["splash_icon_background"], "splash_icon_background")
        assertEquals(hex(DamaskLightColors.primary), light["brand_primary"], "brand_primary")
        assertEquals(hex(DamaskDarkColors.primary), light["car_accent"], "car_accent")
    }
}
