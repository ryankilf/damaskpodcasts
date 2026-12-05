package uk.co.kilfeder.damask.podcasts.presentation.app

import kotlinx.coroutines.flow.StateFlow
import uk.co.kilfeder.damask.podcasts.core.data.desktopDataDirectory
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadPlatform
import uk.co.kilfeder.damask.podcasts.presentation.downloads.NetworkStatus

/**
 * Downloads on the desktop: a folder beside the database, on the network [DesktopNetwork] sees
 * (never metered). Streaming leaves no temporary copies, since FFmpeg reads straight from the
 * network.
 */
internal object DesktopDownloads : DownloadPlatform {
    private val folder = desktopDataDirectory().resolve("downloads")
    override val network: StateFlow<NetworkStatus> = DesktopNetwork.status
    override val directory: String = folder.absolutePath

    override fun freeBytes(): Long = freeBytesAt(folder)
}
