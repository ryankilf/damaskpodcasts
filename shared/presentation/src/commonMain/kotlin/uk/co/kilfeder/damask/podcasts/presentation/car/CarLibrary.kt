package uk.co.kilfeder.damask.podcasts.presentation.car

import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.core.rotation.Rotation
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.app.freshRotation
import uk.co.kilfeder.damask.podcasts.presentation.episodes.toKey
import uk.co.kilfeder.damask.podcasts.presentation.episodes.toRow
import uk.co.kilfeder.damask.podcasts.presentation.format.lastPlayed
import uk.co.kilfeder.damask.podcasts.presentation.genres.genresWithShows
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource
import uk.co.kilfeder.damask.podcasts.presentation.shows.sortShows

/** The longest list sent to the car: more than anyone scrolls while driving. */
private const val CAR_LIST_LIMIT = 50

/**
 * What the car lists (design: Damask for Android Auto): four tabs, Up Next and In progress
 * playing directly, Genres and Shows opening one more list. Browse and play only. Played
 * episodes never appear. Every list reuses the phone's own order and rules. Playing and the
 * car's buttons are [CarControls]; pictures are [CarArtworkSource].
 */
class CarLibrary internal constructor(private val graph: AppGraph) {
    /** Emits whenever the library changes (after the first state), so the car can refresh its lists. */
    val changes: Flow<Unit> get() = graph.library.drop(1).map { }

    suspend fun children(parentId: String): List<CarItem> {
        val rotation = graph.freshRotation()
        return when (val node = CarIds.parse(parentId)) {
            CarNode.Root -> CarTab.entries.map { tab(it) }
            is CarNode.Tab -> tabChildren(node.tab, rotation)
            is CarNode.Genre -> rotation.genreQueue(CategoryId(node.categoryId)).take(CAR_LIST_LIMIT).toList()
                .map { episode(it, rotation, PlaySource.Genre(node.categoryId)) }
            is CarNode.Show -> rotation.showOrder(ShowId(node.showId)).filter { !it.isPlayed }.take(CAR_LIST_LIMIT)
                .map { episode(it, rotation, PlaySource.Show(node.showId)) }
            is CarNode.Episode, null -> emptyList()
        }
    }

    suspend fun item(mediaId: String): CarItem? {
        val rotation = graph.freshRotation()
        return when (val node = CarIds.parse(mediaId)) {
            CarNode.Root, null -> null
            is CarNode.Tab -> tab(node.tab)
            is CarNode.Genre -> rotation.genresWithShows().firstOrNull { it.id.value == node.categoryId }
                ?.let { genre(it, rotation) }
            is CarNode.Show -> rotation.library.showsById[ShowId(node.showId)]?.let { show(it, rotation) }
            is CarNode.Episode -> rotation.library.episode(node.id.toKey())?.let { episode(it, rotation, node.source) }
        }
    }

    private suspend fun tabChildren(tab: CarTab, rotation: Rotation): List<CarItem> = when (tab) {
        CarTab.UP_NEXT -> rotation.upNext().take(CAR_LIST_LIMIT).toList()
            .map { episode(it, rotation, PlaySource.UpNext) }
        CarTab.IN_PROGRESS -> rotation.inProgress().take(CAR_LIST_LIMIT)
            .map { episode(it, rotation, PlaySource.Resume) }
        CarTab.GENRES -> rotation.genresWithShows().map { genre(it, rotation) }
        CarTab.SHOWS -> {
            val order = graph.preferences.values.first().showsOrder
            sortShows(rotation.library.subscribedShows, order, rotation).map { show(it, rotation) }
        }
    }

    private fun tab(tab: CarTab) =
        CarItem(tab.id, title = "", subtitle = CarSubtitle.None, browsable = true, artworkPath = null, tab = tab)

    private fun genre(category: uk.co.kilfeder.damask.podcasts.core.model.Category, rotation: Rotation) = CarItem(
        mediaId = CarIds.of(CarNode.Genre(category.id.value)),
        title = category.name,
        subtitle = CarSubtitle.LastPlayed(rotation.lastPlayed(category.id, graph.wallClockMs())?.summary),
        browsable = true,
        artworkPath = "genre/${category.id.value}",
    )

    private fun show(show: uk.co.kilfeder.damask.podcasts.core.model.Show, rotation: Rotation) = CarItem(
        mediaId = CarIds.of(CarNode.Show(show.id.value)),
        title = show.title,
        subtitle = CarSubtitle.LastPlayed(rotation.lastPlayed(show.id, graph.wallClockMs())?.summary),
        browsable = true,
        artworkPath = "show/${show.id.value}",
    )

    private fun episode(episode: Episode, rotation: Rotation, source: PlaySource): CarItem {
        val row = episode.toRow(rotation.library, rotation, graph.wallClockMs(), graph.downloads.view.value)
        val length = row.length?.summary
        return CarItem(
            mediaId = CarIds.of(CarNode.Episode(row.id, source)),
            title = row.title,
            subtitle = when (source) {
                PlaySource.UpNext -> CarSubtitle.GenreAndShow(row.genre, row.showTitle)
                is PlaySource.Show -> CarSubtitle.DateAndLength(row.published.summary, length)
                else -> CarSubtitle.ShowAndLength(row.showTitle, length)
            },
            browsable = false,
            // The show's cover: episode art is mostly the same picture, and one per show caches well.
            artworkPath = "show/${row.id.showId}",
            progress = row.progress,
        )
    }

}
