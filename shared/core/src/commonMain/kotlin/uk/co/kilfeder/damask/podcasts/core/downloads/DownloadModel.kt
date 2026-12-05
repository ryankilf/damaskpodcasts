package uk.co.kilfeder.damask.podcasts.core.downloads

import uk.co.kilfeder.damask.podcasts.core.model.GIBIBYTE
import uk.co.kilfeder.damask.podcasts.core.model.MEBIBYTE
import uk.co.kilfeder.damask.podcasts.core.model.HALF_YEAR_DAYS
import uk.co.kilfeder.damask.podcasts.core.model.DAY_MS
import uk.co.kilfeder.damask.podcasts.core.model.DownloadOrigin
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey

/** Spec › Storage › Downloads: the listener's download settings, per device. */
data class DownloadPolicy(
    /** Auto download: keep the top of Up Next downloaded. Off until switched on. */
    val autoDownload: Boolean = false,
    /** Auto download keeps at most this many of Up Next's first episodes. */
    val autoCount: Int = DEFAULT_AUTO_COUNT,
    /** …and at most this much of them. Downloads you chose don't count. */
    val autoLimitBytes: Long = DEFAULT_AUTO_LIMIT_BYTES,
    /** Auto download may use mobile data (never while roaming is off, never with Data Saver). */
    val autoOnMobile: Boolean = false,
    /** Auto delete this many days after the episode is played; null = never. */
    val deleteAfterPlayedDays: Int? = DEFAULT_DELETE_AFTER_PLAYED_DAYS,
    /** Auto delete an unplayed download this many days after it was downloaded; null = never. */
    val deleteUnplayedAfterDays: Int? = DEFAULT_DELETE_UNPLAYED_DAYS,
    /** Ask before a download you start uses mobile data. */
    val askBeforeMobile: Boolean = true,
    /** Off: nothing downloads while roaming. On: roaming counts as mobile data. */
    val allowRoaming: Boolean = false,
) {
    companion object {
        const val DEFAULT_AUTO_COUNT = 5
        const val DEFAULT_AUTO_LIMIT_BYTES = GIBIBYTE
        const val DEFAULT_DELETE_AFTER_PLAYED_DAYS = 1
        const val DEFAULT_DELETE_UNPLAYED_DAYS = HALF_YEAR_DAYS

        /** The pickers' choices (null = Never), in the order they're listed. */
        val AUTO_COUNT_CHOICES = listOf(1, 3, 5, 10, 20)
        val AUTO_LIMIT_CHOICES = listOf(250, 500, 1024, 2048, 5120).map { it * MEBIBYTE }
        val AFTER_PLAYED_CHOICES = listOf(null, 1, 3, 7)
        val UNPLAYED_CHOICES = listOf(null, 7, 30, 91, DEFAULT_DELETE_UNPLAYED_DAYS, 365)
    }
}

/** The kinds of network the rules tell apart. A phone's hotspot counts as Wi-Fi. */
enum class NetworkKind { NONE, WIFI, MOBILE, ROAMING }

/** The network now, and whether Data Saver (Android) or Low Data Mode (iOS) is on. */
data class Connection(val kind: NetworkKind, val dataSaver: Boolean = false) {
    val online: Boolean get() = kind != NetworkKind.NONE
}

enum class DownloadState { QUEUED, DONE, FAILED }

/** One row of the `download` table. */
data class DownloadRecord(
    val key: EpisodeKey,
    val origin: DownloadOrigin,
    val state: DownloadState,
    /** The listener said "Download now on mobile data" for it. */
    val mobileOk: Boolean = false,
    val requestedAtMs: Long = 0,
    val completedAtMs: Long? = null,
    /** The file's size, once done. */
    val bytes: Long? = null,
    val path: String? = null,
)

/** Why a queued download isn't running, by the network rules. A full device is told apart in the view. */
enum class Hold { OFFLINE, WIFI }

/** What auto download should do now: start these, delete those. */
data class AutoPlan(val fetch: List<EpisodeKey>, val drop: List<EpisodeKey>)

internal fun Int.days(): Long = this * DAY_MS
