package uk.co.kilfeder.damask.podcasts.presentation.format

import uk.co.kilfeder.damask.podcasts.core.model.Show
import uk.co.kilfeder.damask.podcasts.core.rotation.Library
import uk.co.kilfeder.damask.podcasts.presentation.genres.GenreHue
import uk.co.kilfeder.damask.podcasts.presentation.genres.hueOf

/**
 * A picture wherever one is shown (rows, headers, the player, the car, a genre's cover stack):
 * its [url], and what stands in while it loads or if there isn't one. Every model with artwork
 * carries this, rather than its own url and fallback pair.
 */
data class ArtworkUi(val url: String?, val fallback: ArtworkFallback) {
    companion object {
        /**
         * [url], or [title]'s initials on [hue] (grey: a show not in the library, or with no
         * genre), with [under] (its show's cover) beneath an episode's art.
         */
        fun of(url: String?, title: String, hue: GenreHue = GenreHue.GREY, under: String? = null): ArtworkUi =
            ArtworkUi(url, ArtworkFallback.of(title, hue, under))
    }
}

/** A show's own cover, on its genre's colour (grey when it has none). */
internal fun Library.artworkOf(show: Show): ArtworkUi = ArtworkUi.of(show.imageUrl, show.title, hueOf(show))

/**
 * An episode's art ([url], its own), over its show's cover and initials on its genre's colour:
 * a show that's gone falls back to [showTitle]'s initials on grey.
 */
internal fun Library.episodeArtwork(url: String?, show: Show?, showTitle: String): ArtworkUi =
    ArtworkUi.of(url, showTitle, show?.let(::hueOf) ?: GenreHue.GREY, show?.imageUrl)
