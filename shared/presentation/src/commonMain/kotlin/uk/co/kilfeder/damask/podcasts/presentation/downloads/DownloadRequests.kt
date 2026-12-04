package uk.co.kilfeder.damask.podcasts.presentation.downloads

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.core.downloads.DownloadRules
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey
import uk.co.kilfeder.damask.podcasts.presentation.format.Sizes

/** How long a deleted download can be brought back (the snackbar's Undo). */
private const val UNDO_MS = 6_000L

/** "You're on mobile data": how many episodes, and about how big ("64 MB"). */
data class MobileDataPromptUi(val count: Int, val size: String)

/** Something to say once, as a snackbar with Undo. */
internal sealed interface DownloadEvent {
    /** Don't ask again was ticked: [keys] started on mobile data. */
    data class StoppedAsking(val keys: List<EpisodeKey>, val bytes: Long) : DownloadEvent

    /** Downloads deleted from the Downloads list; Undo brings them back. */
    data class Deleted(val keys: List<EpisodeKey>) : DownloadEvent
}

/** The mobile-data dialog's answers (the shell shows it, whoever asked). */
interface MobileDataAnswers {
    /** "Download now on mobile data"; with [dontAskAgain], the setting goes off and a snackbar says so. */
    fun onMobileDataDownloadNow(dontAskAgain: Boolean)

    /** "Wait for Wi-Fi", or the dialog dismissed: queued, waiting for Wi-Fi. */
    fun onMobileDataWait()
}

/**
 * Asking for downloads, with the mobile-data question in the way when it applies (spec ›
 * Storage › Networks), and deletes that can be undone. One per process, so the episode screen and
 * Download episodes share one dialog and one snackbar.
 */
internal class DownloadRequests(
    private val downloads: Downloads,
    private val scope: CoroutineScope,
) : MobileDataAnswers {
    private data class Pending(val keys: List<EpisodeKey>, val bytes: Long)

    private val pending = MutableStateFlow<Pending?>(null)
    private val _events = MutableSharedFlow<DownloadEvent>(extraBufferCapacity = 1)
    private val _deleting = MutableStateFlow<Set<EpisodeKey>>(emptySet())

    val prompt: StateFlow<MobileDataPromptUi?> = pending
        .map { p -> p?.let { MobileDataPromptUi(it.keys.size, Sizes.bytes(it.bytes)) } }
        .stateIn(scope, SharingStarted.Eagerly, null)
    val events: SharedFlow<DownloadEvent> = _events.asSharedFlow()

    /** Deleted from the list, but still on disk until Undo's chance has passed. */
    val deleting: StateFlow<Set<EpisodeKey>> = _deleting.asStateFlow()

    /** Downloads [keys] ([bytes] about), asking first if it would use mobile data. */
    fun ask(keys: List<EpisodeKey>, bytes: Long) {
        if (keys.isEmpty()) return
        val view = downloads.view.value
        if (DownloadRules.asksAboutMobile(view.connection, view.policy)) {
            pending.value = Pending(keys, bytes)
        } else {
            scope.launch { downloads.request(keys, mobileOk = false) }
        }
    }

    override fun onMobileDataDownloadNow(dontAskAgain: Boolean) {
        val asked = pending.value ?: return
        pending.value = null
        scope.launch {
            downloads.request(asked.keys, mobileOk = true)
            if (dontAskAgain) {
                setAsk(false)
                _events.tryEmit(DownloadEvent.StoppedAsking(asked.keys, asked.bytes))
            }
        }
    }

    override fun onMobileDataWait() {
        val asked = pending.value ?: return
        pending.value = null
        scope.launch { downloads.request(asked.keys, mobileOk = false) }
    }

    /** Undo on "We won't ask about mobile data again": asks again, pausing what had started. */
    fun undoStoppedAsking(event: DownloadEvent.StoppedAsking) {
        scope.launch {
            setAsk(true)
            event.keys.forEach { downloads.allowMobile(it, allowed = false) }
            pending.value = Pending(event.keys, event.bytes)
        }
    }

    /** Deletes [keys] after Undo's chance; until then they're only hidden. */
    fun deleteWithUndo(keys: List<EpisodeKey>) {
        _deleting.update { it + keys }
        _events.tryEmit(DownloadEvent.Deleted(keys))
        scope.launch {
            delay(UNDO_MS)
            val still = keys.filter { it in _deleting.value }
            downloads.remove(still)
            _deleting.update { it - still.toSet() }
        }
    }

    fun undoDelete(event: DownloadEvent.Deleted) = _deleting.update { it - event.keys.toSet() }

    private suspend fun setAsk(value: Boolean) {
        val settings = downloads.settings.value
        downloads.setSettings(settings.copy(policy = settings.policy.copy(askBeforeMobile = value)))
    }
}
