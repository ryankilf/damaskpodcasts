package uk.co.kilfeder.damask.podcasts.presentation.playback

import uk.co.kilfeder.damask.podcasts.presentation.format.episodeArtwork
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import kotlinx.coroutines.flow.combine
import uk.co.kilfeder.damask.podcasts.presentation.format.fraction
import uk.co.kilfeder.damask.podcasts.presentation.app.stateInUi
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.format.ArtworkUi

/** The mini-player above the tabs (design hand-off › MiniPlayer). */
data class MiniPlayerUi(
    val id: EpisodeId,
    val title: String,
    val showTitle: String,
    val artwork: ArtworkUi,
    val isPlaying: Boolean,
    val buffering: Boolean,
    /** 0..1; null when the length isn't known. */
    val progress: Float?,
    /** The device it's playing on when casting ("Living room"); null = here, or still connecting. */
    val castDevice: String? = null,
)

data class MiniPlayerUiState(
    /** null = nothing loaded: no mini-player. */
    val player: MiniPlayerUi? = null,
)

class MiniPlayerViewModel internal constructor(private val graph: AppGraph) : ViewModel() {
    /** What's playing, with its show's genre colour for the artwork placeholder. */
    val uiState: StateFlow<MiniPlayerUiState> = combine(
        graph.playback.state,
        graph.rotation,
        graph.playback.castTarget,
    ) { now, rotation, cast ->
        val library = rotation.library
        MiniPlayerUiState(
            now?.let {
                val show = library.showsById[ShowId(it.id.showId)]
                MiniPlayerUi(
                    id = it.id,
                    title = it.title,
                    showTitle = it.showTitle,
                    artwork = library.episodeArtwork(it.artworkUrl, show, it.showTitle),
                    isPlaying = it.isPlaying,
                    buffering = it.buffering,
                    progress = fraction(it.positionMs, it.durationMs),
                    castDevice = cast?.takeUnless { target -> target.connecting }?.device,
                )
            },
        )
    }.stateInUi(viewModelScope, MiniPlayerUiState())

    fun onPlayPause() = graph.playback.togglePlayPause()
}
