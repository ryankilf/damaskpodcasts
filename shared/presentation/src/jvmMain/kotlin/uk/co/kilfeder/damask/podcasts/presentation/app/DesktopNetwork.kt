package uk.co.kilfeder.damask.podcasts.presentation.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import uk.co.kilfeder.damask.podcasts.core.model.SECOND_MS
import uk.co.kilfeder.damask.podcasts.presentation.downloads.NetworkStatus
import uk.co.kilfeder.damask.podcasts.presentation.downloads.NetworkType
import java.net.NetworkInterface
import java.net.SocketException

/** How often the desktop looks at its network interfaces: the JVM can't be told when they change. */
private const val POLL_MS = 5 * SECOND_MS

/**
 * The desktop's network, for offline (spec › Storage › Offline): online while any real
 * interface (not loopback or virtual) is up with a routable address. A computer rarely pays by
 * the megabyte and there's no reliable way to ask, so online is always [NetworkType.WIFI].
 * Coarse on purpose: a connected network with no internet still counts as online, and a failed
 * transfer is then retried as on any other network.
 */
internal object DesktopNetwork {
    val status: StateFlow<NetworkStatus> = flow {
        while (true) {
            emit(NetworkStatus(if (hasNetwork()) NetworkType.WIFI else NetworkType.NONE))
            delay(POLL_MS)
        }
    }
        .distinctUntilChanged()
        .stateIn(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            started = SharingStarted.Eagerly,
            initialValue = NetworkStatus(NetworkType.WIFI),
        )

    private fun hasNetwork(): Boolean = try {
        NetworkInterface.networkInterfaces().anyMatch { nic ->
            nic.isUp && !nic.isLoopback && !nic.isVirtual &&
                nic.inetAddresses().anyMatch { !it.isLoopbackAddress && !it.isLinkLocalAddress }
        }
    } catch (_: SocketException) {
        true // Can't tell: don't strand downloads by guessing offline.
    }
}
