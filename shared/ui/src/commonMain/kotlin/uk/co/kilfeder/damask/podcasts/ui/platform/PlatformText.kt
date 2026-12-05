package uk.co.kilfeder.damask.podcasts.ui.platform

import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_title
import uk.co.kilfeder.damask.podcasts.ui.resources.genres_last
import uk.co.kilfeder.damask.podcasts.ui.resources.genres_never
import uk.co.kilfeder.damask.podcasts.ui.resources.home_in_progress
import uk.co.kilfeder.damask.podcasts.ui.resources.home_up_next
import uk.co.kilfeder.damask.podcasts.ui.resources.mark_played
import uk.co.kilfeder.damask.podcasts.ui.resources.row_meta
import uk.co.kilfeder.damask.podcasts.ui.resources.skip_back
import uk.co.kilfeder.damask.podcasts.ui.resources.skip_forward
import uk.co.kilfeder.damask.podcasts.ui.resources.tab_genres
import uk.co.kilfeder.damask.podcasts.ui.resources.tab_shows

/**
 * Words a platform shows outside the app's screens (the car, notifications, system media
 * controls), read from the same strings the screens use, so the car can't say "Up Next" while
 * the phone says "Up next". Add an entry here rather than a copy in a platform's resources.
 */
enum class PlatformText(internal val resource: StringResource) {
    UP_NEXT(Res.string.home_up_next),
    IN_PROGRESS(Res.string.home_in_progress),
    GENRES(Res.string.tab_genres),
    SHOWS(Res.string.tab_shows),

    /** "%1$s · %2$s": two facts about a row. */
    META(Res.string.row_meta),

    /** "Last played %1$s". */
    LAST_PLAYED(Res.string.genres_last),
    NOT_PLAYED(Res.string.genres_never),
    MARK_PLAYED(Res.string.mark_played),
    SKIP_BACK(Res.string.skip_back),
    SKIP_FORWARD(Res.string.skip_forward),
    DOWNLOADS(Res.string.dl_title),
}

/** The words, filled in with [args]. */
suspend fun PlatformText.text(vararg args: Any): String = getString(resource, *args)
