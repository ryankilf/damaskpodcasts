package uk.co.kilfeder.damask.podcasts.presentation.playback

import uk.co.kilfeder.damask.podcasts.presentation.episodes.toId
import uk.co.kilfeder.damask.podcasts.presentation.episodes.key
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.core.model.PlayContext
import uk.co.kilfeder.damask.podcasts.core.model.PositionState
import uk.co.kilfeder.damask.podcasts.core.rotation.Library
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph

/** Everything needed to start one episode: the engine request and the session's details. */
internal data class PlaybackPlan(
    val request: MediaRequest,
    val context: PlayContext,
    val categoryId: CategoryId?,
    val durationMs: Long?,
    /** The place it resumes from, kept to check against the real length once it's known. */
    val resumed: PositionState?,
) {
    companion object {
        /** null when the episode or its audio address is gone (it left the feed). */
        suspend fun of(
            graph: AppGraph,
            library: Library,
            key: EpisodeKey,
            requested: PlayContext?,
            speed: Float,
        ): PlaybackPlan? {
            val episode = library.episode(key) ?: return null
            val resumed = resumedPosition(graph, library, episode)
            val media = graph.onDb { graph.episodes.media(key) } ?: return null
            val show = library.showsById[key.showId]
            return PlaybackPlan(
                request = MediaRequest(
                    mediaId = key.toId().key,
                    uri = media.localPath ?: media.url,
                    startMs = resumed?.positionMs ?: 0,
                    title = episode.title,
                    showTitle = show?.title.orEmpty(),
                    artworkUrl = episode.imageUrl,
                    speed = speed,
                    videoUri = media.videoUrl,
                ),
                context = requested ?: episode.position?.context ?: PlayContext.None,
                categoryId = show?.let(library::effectiveCategory),
                durationMs = episode.durationMs,
                resumed = resumed,
            )
        }

        /**
         * The saved position when the episode is in progress. Whether its copy's length changed
         * (ads) can only be told once the player has the copy: see [ListeningSession.adRewind].
         */
        private fun resumedPosition(graph: AppGraph, library: Library, episode: Episode): PositionState? {
            val saved = episode.position ?: return null
            val show = library.showsById[episode.key.showId] ?: return null
            return saved.takeIf { graph.rules.isInProgress(episode, show, graph.wallClockMs()) }
        }
    }
}
