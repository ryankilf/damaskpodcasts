package uk.co.kilfeder.damask.podcasts.presentation.downloads

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadRules
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeId
import uk.co.kilfeder.damask.podcasts.presentation.episodes.toKey

/** The download button on an episode's screen and on Now Playing (spec › Storage › Downloading). */
interface EpisodeDownloadActions {
    /** What it does follows its state: download, cancel, go ahead on mobile data, Keep, retry. */
    fun onDownloadButton()

    /** Keep: a temporary copy becomes a download, with no network. */
    fun onKeep()

    /** The downloaded tick's menu: Delete download, with Undo (as the Downloads list does). */
    fun onRemoveDownload()
}

/**
 * One episode's download actions, wherever they're offered (its button, the Downloads list's rows),
 * so each does the same thing everywhere. They outlive the screen (the process scope): each is quick.
 */
internal class EpisodeDownloads(private val graph: AppGraph, private val id: EpisodeId) : EpisodeDownloadActions {
    private val key get() = id.toKey()

    override fun onDownloadButton() {
        graph.scope.launch {
            val episode = graph.rotation.first().library.episode(key) ?: return@launch
            when (graph.downloads.view.value.status(episode).kind) {
                DownloadKind.NONE, DownloadKind.FAILED ->
                    graph.downloadRequests.ask(listOf(key), DownloadRules.estimateBytes(episode))
                DownloadKind.DOWNLOADING, DownloadKind.QUEUED, DownloadKind.WAITING_FOR_SPACE -> cancelNow()
                // Tapping the hourglass is asking to go ahead on mobile data.
                DownloadKind.WAITING_FOR_WIFI -> graph.downloads.allowMobile(key, allowed = true)
                DownloadKind.TEMPORARY -> graph.downloads.keep(key, episode.audioUrl)
                DownloadKind.DOWNLOADED, DownloadKind.UNAVAILABLE -> Unit
            }
        }
    }

    override fun onKeep() {
        graph.scope.launch { graph.downloads.keep(key, graph.rotation.first().library.episode(key)?.audioUrl) }
    }

    override fun onRemoveDownload() = graph.downloadRequests.deleteWithUndo(listOf(key))

    /** Stops one under way or waiting: nothing to undo, as nothing was saved yet. */
    fun onCancel() {
        graph.scope.launch { cancelNow() }
    }

    private suspend fun cancelNow() = graph.downloads.remove(listOf(key))
}
