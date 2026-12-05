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
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketException

/** How often the desktop asks for a route: the JVM can't be told when the network changes. */
private const val POLL_MS = 5 * SECOND_MS

/**
 * Documentation addresses (TEST-NET-1 and 2001:db8::), so the question names no real server. Nothing
 * is sent to them: connecting a UDP socket only looks up the route.
 */
private val PROBES = listOf("192.0.2.1", "2001:db8::1")
private const val DISCARD_PORT = 9

/**
 * The desktop's network, for offline (spec › Storage › Offline): online while the system has a
 * route to the internet. Asking about interfaces instead was wrong: emulators and virtual machines
 * keep bridges up with private addresses after Wi-Fi goes off. A computer rarely pays by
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

    private fun hasNetwork(): Boolean = PROBES.any(::hasRoute)

    private fun hasRoute(address: String): Boolean = try {
        DatagramSocket().use { socket ->
            socket.connect(InetSocketAddress(InetAddress.getByName(address), DISCARD_PORT))
            socket.isConnected && !socket.localAddress.isAnyLocalAddress
        }
    } catch (_: SocketException) {
        false // "Network is unreachable": no route.
    }
}
