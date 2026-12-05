package uk.co.kilfeder.damask.podcasts.presentation.app

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSettings
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSettingsKeys
import uk.co.kilfeder.damask.podcasts.presentation.shows.ShowsOrder

/** Settings › Theme and colours › Mode. Automatic follows the system; it's the default. */
enum class ThemeMode { LIGHT, DARK, AUTOMATIC }

/** This device's preferences (the `app_setting` table). */
data class AppSettings(
    /** "Hide explicit": a plain preference, off by default. */
    val hideExplicit: Boolean = false,
    /** Settings › Theme and colours › "Your colours" (Material You). Off by default: Damask's own colours. */
    val useWallpaperColours: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.AUTOMATIC,
    /** Shows' sort order, remembered. */
    val showsOrder: ShowsOrder = ShowsOrder.A_TO_Z,
    /** Settings › Autoplay: when an episode finishes, play what follows it. On by default. */
    val autoplay: Boolean = true,
    /** The last playback speed chosen on this device; every episode starts at it. */
    val speed: Float = 1f,
)

internal class UserPreferencesRepository(private val db: DamaskDatabase) {
    private val stored: Flow<Map<String, String>> = db.appSettingQueries.selectAll().asFlow()
        .mapToList(Dispatchers.Default)
        .map { rows -> rows.associate { it.key to it.value_ } }

    val values: Flow<AppSettings> = stored
        .map { map ->
            AppSettings(
                hideExplicit = map[HIDE_EXPLICIT] == TRUE,
                useWallpaperColours = map[WALLPAPER_COLOURS] == TRUE,
                themeMode = ThemeMode.entries.firstOrNull { it.name == map[THEME_MODE] } ?: ThemeMode.AUTOMATIC,
                showsOrder = ShowsOrder.entries.firstOrNull { it.name == map[SHOWS_ORDER] } ?: ShowsOrder.A_TO_Z,
                autoplay = map[AUTOPLAY] != FALSE,
                speed = map[SPEED]?.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f } ?: 1f,
            )
        }

    /** Download settings (spec › Storage › Download settings). */
    val downloads: Flow<DownloadSettings> = stored.map(DownloadSettingsKeys::read).distinctUntilChanged()

    fun setDownloads(value: DownloadSettings) =
        DownloadSettingsKeys.write(value).forEach { (key, text) -> db.appSettingQueries.put(key, text) }

    fun setHideExplicit(value: Boolean) = put(HIDE_EXPLICIT, value)

    fun setUseWallpaperColours(value: Boolean) = put(WALLPAPER_COLOURS, value)

    fun setThemeMode(value: ThemeMode) = db.appSettingQueries.put(THEME_MODE, value.name)

    fun setAutoplay(value: Boolean) = put(AUTOPLAY, value)

    fun setSpeed(value: Float) = db.appSettingQueries.put(SPEED, value.toString())

    fun setShowsOrder(value: ShowsOrder) = db.appSettingQueries.put(SHOWS_ORDER, value.name)

    private fun put(key: String, value: Boolean) = db.appSettingQueries.put(key, if (value) TRUE else FALSE)

    private companion object {
        const val HIDE_EXPLICIT = "hide_explicit"
        const val WALLPAPER_COLOURS = "use_wallpaper_colours"
        const val THEME_MODE = "theme_mode"
        const val SHOWS_ORDER = "shows_order"
        const val AUTOPLAY = "autoplay"
        const val SPEED = "speed"
        const val TRUE = "true"
        const val FALSE = "false"
    }
}
