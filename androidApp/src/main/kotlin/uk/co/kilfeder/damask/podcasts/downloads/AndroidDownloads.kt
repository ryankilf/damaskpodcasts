package uk.co.kilfeder.damask.podcasts.downloads

import uk.co.kilfeder.damask.podcasts.presentation.app.freeBytesAt
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.StateFlow
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadPlatform
import uk.co.kilfeder.damask.podcasts.presentation.downloads.NetworkStatus
import uk.co.kilfeder.damask.podcasts.presentation.downloads.StreamingCache
import java.io.File

/**
 * Downloads on Android: the app's own external files folder (no permission; removed on
 * uninstall), the default network, the player's cache, and a foreground service while downloads
 * are pending so they carry on with the app in the background.
 */
internal class AndroidDownloads(private val context: Context) : DownloadPlatform {
    private val monitor = NetworkMonitor(context)
    private val folder = File(context.getExternalFilesDir(null) ?: context.filesDir, "downloads")

    override val network: StateFlow<NetworkStatus> = monitor.status
    override val directory: String = folder.absolutePath
    override val cache: StreamingCache by lazy { CachedAudio(context) }

    override fun freeBytes(): Long = freeBytesAt(folder)

    override fun onPendingChanged(pending: Boolean) {
        val intent = Intent(context, DownloadService::class.java)
        if (pending) DownloadService.start(context, intent) else context.stopService(intent)
    }
}
