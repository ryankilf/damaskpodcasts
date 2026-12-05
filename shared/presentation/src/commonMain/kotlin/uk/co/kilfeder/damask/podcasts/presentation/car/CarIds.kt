package uk.co.kilfeder.damask.podcasts.presentation.car

import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource

/** The four tabs the car shows (its maximum), in order (design: Damask for Android Auto). */
enum class CarTab(val id: String) {
    UP_NEXT("tab/upnext"),
    IN_PROGRESS("tab/inprogress"),
    GENRES("tab/genres"),
    SHOWS("tab/shows"),
}

/** What a car's media ID names. */
sealed interface CarNode {
    data object Root : CarNode

    data class Tab(val tab: CarTab) : CarNode

    data class Genre(val categoryId: String) : CarNode

    data class Show(val showId: String) : CarNode

    /** An episode, with where it was listed: that's what plays after it (autoplay's context). */
    data class Episode(val id: EpisodeId, val source: PlaySource) : CarNode
}

/**
 * The car's media IDs: readable paths whose parts are percent-escaped, so a GUID with a slash
 * in it can't break them. An episode's ID carries its list (u: Up Next, p: In progress, g: a
 * genre, s: a show), so playing it from the car keeps the same context as on the phone.
 */
object CarIds {
    const val ROOT = "damask"
    private const val SEP = '/'

    fun of(node: CarNode): String = when (node) {
        CarNode.Root -> ROOT
        is CarNode.Tab -> node.tab.id
        is CarNode.Genre -> join("genre", node.categoryId)
        is CarNode.Show -> join("show", node.showId)
        is CarNode.Episode -> when (val source = node.source) {
            is PlaySource.Genre -> join("ep", "g", source.categoryId, node.id.showId, node.id.guid)
            is PlaySource.Show -> join("ep", "s", node.id.showId, node.id.guid)
            PlaySource.UpNext -> join("ep", "u", node.id.showId, node.id.guid)
            else -> join("ep", "p", node.id.showId, node.id.guid)
        }
    }

    fun parse(id: String): CarNode? {
        if (id == ROOT) return CarNode.Root
        CarTab.entries.firstOrNull { it.id == id }?.let { return CarNode.Tab(it) }
        val parts = id.split(SEP).map(::unescape)
        return when {
            parts.size == 2 && parts[0] == "genre" -> CarNode.Genre(parts[1])
            parts.size == 2 && parts[0] == "show" -> CarNode.Show(parts[1])
            parts.size == EPISODE_IN_GENRE && parts[0] == "ep" && parts[1] == "g" -> {
                val (genre, show, guid) = parts.drop(2)
                CarNode.Episode(EpisodeId(show, guid), PlaySource.Genre(genre))
            }
            parts.size == EPISODE && parts[0] == "ep" -> {
                val (list, show, guid) = parts.drop(1)
                episode(list, EpisodeId(show, guid))
            }
            else -> null
        }
    }

    /**
     * Row pictures go by the same path as their node, so [CarArtworkSource] reads them with [parse]:
     * a genre's next show's cover, or a show's. An episode uses its show's (one per show caches well).
     */
    fun genreArtwork(categoryId: String): String = of(CarNode.Genre(categoryId))

    /** A show's cover: its rows, its episodes' rows, and the playing episode. */
    fun showArtwork(showId: String): String = of(CarNode.Show(showId))

    /** The cover of the show the episode with media ID [episodeKey] ([EpisodeId.key]) belongs to. */
    fun episodeArtwork(episodeKey: String): String = showArtwork(episodeKey.substringBefore(SEP))

    private fun episode(list: String, id: EpisodeId): CarNode.Episode? = when (list) {
        "u" -> CarNode.Episode(id, PlaySource.UpNext)
        "p" -> CarNode.Episode(id, PlaySource.Resume)
        "s" -> CarNode.Episode(id, PlaySource.Show(id.showId))
        else -> null
    }

    private fun join(vararg parts: String) = parts.joinToString(SEP.toString(), transform = ::escape)

    private fun escape(part: String) = part.replace("%", "%25").replace("/", "%2F")

    private fun unescape(part: String) = part.replace("%2F", "/").replace("%25", "%")

    private const val EPISODE = 4
    private const val EPISODE_IN_GENRE = 5
}
