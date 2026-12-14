package uk.co.kilfeder.damask.podcasts.presentation.episodes

import uk.co.kilfeder.damask.podcasts.presentation.playback.skipBack
import uk.co.kilfeder.damask.podcasts.presentation.playback.skipForward
import uk.co.kilfeder.damask.podcasts.presentation.playback.Speeds
import uk.co.kilfeder.damask.podcasts.presentation.playback.cycleSpeed
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaybackFailure
import uk.co.kilfeder.damask.podcasts.presentation.downloads.EpisodeDownloadActions
import uk.co.kilfeder.damask.podcasts.presentation.downloads.EpisodeDownloads
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadsView
import uk.co.kilfeder.damask.podcasts.presentation.playback.toContext
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource
import uk.co.kilfeder.damask.podcasts.presentation.format.fraction
import uk.co.kilfeder.damask.podcasts.presentation.app.stateInUi
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.core.model.Episode
import uk.co.kilfeder.damask.podcasts.core.rotation.Library
import uk.co.kilfeder.damask.podcasts.core.rotation.Rotation
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.format.Formats
import uk.co.kilfeder.damask.podcasts.presentation.format.Numbers
import uk.co.kilfeder.damask.podcasts.presentation.playback.NowPlaying

/** The position bar under the artwork: "22:06" played, "−32:04" left. */
data class PlayerPositionUi(
    val played: String,
    /** null when the length isn't known. */
    val remaining: String?,
    /** 0..1. */
    val fraction: Float,
    /** For screen readers: "22:06 of 54:10, 41%". */
    val description: String,
)

/** A link from the show notes, listed under Links. [host] tells apart links with the same text. */
data class NotesLink(val label: String, val url: String, val host: String)

/**
 * One episode, laid out like the design's Now Playing (NowPlayingPane, NowPlayingNotes), as an
 * ordinary pushed screen for now. Playback isn't built yet, so the transport controls are shown
 * but disabled.
 */
data class EpisodeUiState(
    val loading: Boolean = true,
    /** null once loaded means the episode no longer exists (e.g. pruned and never played). */
    val episode: EpisodeRowUi? = null,
    /** The id of the show's genre, which the chip opens (its name is [EpisodeRowUi.genre]); null: none. */
    val genreId: String? = null,
    val position: PlayerPositionUi? = null,
    /** "1×": the speed button's label. */
    val speed: String = "1×",
    /** false where the platform has no player yet: controls show disabled. */
    val playbackAvailable: Boolean = false,
    /** This episode is the one loaded in the player. */
    val isCurrent: Boolean = false,
    val isPlaying: Boolean = false,
    val buffering: Boolean = false,
    /** Why it couldn't play, in plain English. */
    val error: PlaybackFailure? = null,
    val isPlayed: Boolean = false,
    /** Show notes as styled blocks ([ShowNotes]); empty when the feed gave none. */
    val notes: List<NotesBlock> = emptyList(),
    /** The first line of the notes, for the peek under the controls. */
    val notesPreview: String? = null,
    val links: List<NotesLink> = emptyList(),
    /** It has a video version this device can show: the watch toggle (pressing it plays it). */
    val canWatch: Boolean = false,
    /** Showing the video, in the artwork's place. */
    val watching: Boolean = false,
)

class EpisodeViewModel internal constructor(
    private val graph: AppGraph,
    private val id: EpisodeId,
) : ViewModel(), EpisodeDownloadActions by EpisodeDownloads(graph, id) {
    /**
     * The notes, read and parsed only when the library changes (a refresh may rewrite them), not on
     * every tick of the player's position.
     */
    private val notes =
        graph.rotation.map { graph.onDb { graph.episodes.notes(id.toKey()) } }
            .distinctUntilChanged()
            .map(ShowNotes::parse)

    val uiState: StateFlow<EpisodeUiState> =
        combine(graph.rotation, graph.playback.state, graph.downloads.view, notes) { rotation, now, downloads, notes ->
            val library = rotation.library
            val episode = library.episode(id.toKey())
            if (episode == null) {
                EpisodeUiState(loading = false)
            } else {
                withPlayback(stateFor(episode, library, rotation, downloads, notes), now?.takeIf { it.id == id })
            }
        }.stateInUi(viewModelScope, EpisodeUiState())

    /** Plays or pauses this episode; starting it uses [source], else the context saved with it. */
    fun onPlayPause(source: PlaySource? = null) {
        graph.playback.playOrToggle(id, source?.toContext())
    }

    fun onSkipBack() = whenCurrent { graph.playback.skipBack() }

    fun onSkipForward() = whenCurrent { graph.playback.skipForward() }

    /** [fraction] 0..1 of the length. */
    fun onSeek(fraction: Float) = whenCurrent { now ->
        now.durationMs?.let { graph.playback.seekTo((it * fraction.coerceIn(0f, 1f)).toLong()) }
    }

    /** Steps through the player's [Speeds]. */
    fun onCycleSpeed() {
        graph.playback.cycleSpeed(Speeds.PLAYER)
    }

    /**
     * The Played tick: marks played (it keeps playing), or unplayed (which also resets the position,
     * per the spec).
     */
    fun onPlayedChange(played: Boolean) {
        viewModelScope.launch { if (played) graph.markPlayed(id) else graph.markUnplayed(id) }
    }

    /** Holding the Played tick: marks it played and moves on to the next in its queue. Only while it's loaded. */
    fun onPlayedAndNext() = whenCurrent { viewModelScope.launch { graph.markPlayed(id, playNext = true) } }


    /**
     * Watch this episode's video, or back to audio. If it isn't the one playing, watching starts it
     * (from [source], like play), straight onto its video.
     */
    fun onWatchChange(video: Boolean, source: PlaySource? = null) {
        val current = graph.playback.state.value?.id == id
        when {
            current -> graph.playback.watch(video)
            video -> graph.playback.play(id, source?.toContext(), watch = true)
        }
    }

    private fun stateFor(
        episode: Episode,
        library: Library,
        rotation: Rotation,
        downloads: DownloadsView,
        notes: List<NotesBlock>,
    ): EpisodeUiState {
        val category = library.showsById[episode.key.showId]?.let(library::categoryOf)
        val positionMs = episode.position?.positionMs?.takeIf { rotation.isInProgress(episode) } ?: 0
        return EpisodeUiState(
            loading = false,
            episode = episode.toRow(library, rotation, graph.wallClockMs(), downloads),
            genreId = category?.id?.value,
            position = position(positionMs, episode.durationMs),
            isPlayed = episode.isPlayed,
            notes = notes,
            notesPreview = notes.firstOrNull()?.spans?.joinToString("") { it.text }?.lineSequence()?.firstOrNull(),
            links = ShowNotes.links(notes),
            canWatch = episode.hasVideo && graph.playback.playsVideo,
        )
    }

    private fun whenCurrent(block: (NowPlaying) -> Unit) {
        graph.playback.state.value?.takeIf { it.id == id }?.let(block)
    }

    private fun withPlayback(state: EpisodeUiState, now: NowPlaying?): EpisodeUiState {
        val base = state.copy(playbackAvailable = graph.playback.available)
        if (now == null) return base
        return base.copy(
            isCurrent = true,
            isPlaying = now.isPlaying,
            buffering = now.buffering,
            error = now.error,
            position = position(now.positionMs, now.durationMs),
            speed = Numbers.speed(now.speed),
            canWatch = now.canWatch,
            watching = now.watching,
        )
    }
}

private fun position(positionMs: Long, totalMs: Long?): PlayerPositionUi {
    val played = Formats.clock(positionMs)
    if (totalMs == null || totalMs <= 0) return PlayerPositionUi(played, null, 0f, played)
    val fraction = fraction(positionMs, totalMs) ?: 0f
    val percent = (fraction * PERCENT).toInt()
    return PlayerPositionUi(
        played = played,
        remaining = "−" + Formats.clock(totalMs - positionMs),
        fraction = fraction,
        description = "$played of ${Formats.clock(totalMs)}, $percent%",
    )
}

private const val PERCENT = 100
