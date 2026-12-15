package uk.co.kilfeder.damask.podcasts.presentation.app

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.core.model.HOUR_MS
import uk.co.kilfeder.damask.podcasts.core.model.MINUTE_MS

/** Feeds are checked again once the last check is this old: when the app opens, and while it runs. */
private const val STALE_AFTER_MS = HOUR_MS

/** How often a running app looks at whether they're stale. */
private const val LOOK_EVERY_MS = 15 * MINUTE_MS

/** Asking for new episodes now: the desktop's Library › Check for new episodes. */
fun interface RefreshIntents {
    fun onRefresh()
}

/**
 * Checking every subscribed feed for new episodes (spec › Polite background work): Home's pull down,
 * Check now and the desktop's ⌘R, and by itself when the app opens and every so often while it runs.
 * One at a time; asking while one runs does nothing. Skipped while offline: a refresh then would
 * only record failures.
 */
class FeedRefreshes internal constructor(private val graph: AppGraph) {
    private val running = MutableStateFlow(false)

    /** A refresh is running, whoever started it: Home's spinner. */
    val refreshing: StateFlow<Boolean> = running.asStateFlow()

    fun refresh() {
        if (!running.compareAndSet(expect = false, update = true)) return
        graph.scope.launch {
            try {
                graph.refreshFeeds()
            } finally {
                running.value = false
            }
        }
    }

    /** Refreshes when the feeds are stale, now and then. Once per process. */
    internal fun start() {
        graph.scope.launch {
            while (true) {
                val last = graph.lastChecked.first()
                val stale = last == null || graph.wallClockMs() - last >= STALE_AFTER_MS
                if (stale && !graph.downloads.view.value.offline) refresh()
                delay(LOOK_EVERY_MS)
            }
        }
    }
}
