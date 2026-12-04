package uk.co.kilfeder.damask.podcasts.presentation.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import uk.co.kilfeder.damask.podcasts.core.data.desktopDataDirectory
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadPlatform
import uk.co.kilfeder.damask.podcasts.presentation.downloads.NetworkStatus
import uk.co.kilfeder.damask.podcasts.presentation.downloads.NetworkType

/**
 * Downloads on the desktop: a folder beside the database, and always on an unmetered network
 * (a computer rarely pays by the megabyte; there's no reliable way to ask). Streaming leaves no
 * temporary copies, since FFmpeg reads straight from the network.
 */
internal object DesktopDownloads : DownloadPlatform {
    private val folder = desktopDataDirectory().resolve("downloads")
    override val network: StateFlow<NetworkStatus> = MutableStateFlow(NetworkStatus(NetworkType.WIFI))
    override val directory: String = folder.absolutePath

    override fun freeBytes(): Long = (if (folder.exists()) folder else folder.parentFile).usableSpace
}
