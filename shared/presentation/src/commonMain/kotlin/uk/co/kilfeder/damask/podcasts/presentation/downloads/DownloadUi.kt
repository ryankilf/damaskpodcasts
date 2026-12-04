package uk.co.kilfeder.damask.podcasts.presentation.downloads

/** An episode's download, as rows and the episode screen show it (spec › Storage › Row states). */
enum class DownloadKind {
    /** Streams when played. The download button shows. */
    NONE,

    /** Only a video: plays, but can't be downloaded. No button, no icon. */
    UNAVAILABLE,

    /** Streamed in full; may be cleared. Keep makes it a download. */
    TEMPORARY,
    QUEUED,
    DOWNLOADING,
    WAITING_FOR_WIFI,
    WAITING_FOR_SPACE,
    DOWNLOADED,
    FAILED,
    ;

    /** Queued, or waiting for Wi-Fi or space: one hourglass on a row. */
    val waiting: Boolean get() = this == QUEUED || this == WAITING_FOR_WIFI || this == WAITING_FOR_SPACE

    /** Plays with no network. */
    val local: Boolean get() = this == DOWNLOADED || this == TEMPORARY
}

/**
 * An episode's download state. [size] is "64 MB" (the file's, once known, else an estimate);
 * [progress] is 0..1 while downloading.
 */
data class DownloadUi(
    val kind: DownloadKind = DownloadKind.NONE,
    val size: String? = null,
    val progress: Float? = null,
) {
    /** Whole percent while downloading. */
    val percent: Int? get() = progress?.let { (it * PERCENT).toInt() }

    companion object {
        private const val PERCENT = 100
        val None = DownloadUi()
    }
}

/** The one banner over a list: offline outranks storage full (which can't matter offline). */
enum class DownloadBanner { OFFLINE, STORAGE_FULL }

internal fun DownloadsView.banner(): DownloadBanner? = when {
    offline -> DownloadBanner.OFFLINE
    available && spaceFull -> DownloadBanner.STORAGE_FULL
    else -> null
}
