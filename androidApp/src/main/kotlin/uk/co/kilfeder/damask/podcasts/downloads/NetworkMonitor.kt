package uk.co.kilfeder.damask.podcasts.downloads

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uk.co.kilfeder.damask.podcasts.presentation.downloads.NetworkStatus
import uk.co.kilfeder.damask.podcasts.presentation.downloads.NetworkType

/**
 * The default network, as downloads see it (spec › Storage › Networks): unmetered counts as Wi-Fi
 * (Wi-Fi, Ethernet, an unmetered hotspot), a metered one as mobile data, or roaming when the
 * network says it is. Data Saver is read each time the network changes.
 */
internal class NetworkMonitor(context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val _status = MutableStateFlow(statusOf(connectivity.getNetworkCapabilities(connectivity.activeNetwork)))
    val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    init {
        connectivity.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    _status.value = statusOf(capabilities)
                }

                override fun onLost(network: Network) {
                    _status.value = statusOf(null)
                }
            },
        )
    }

    private fun statusOf(capabilities: NetworkCapabilities?): NetworkStatus {
        val online = capabilities != null &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val type = when {
            !online -> NetworkType.NONE
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) -> NetworkType.WIFI
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_ROAMING) -> NetworkType.ROAMING
            else -> NetworkType.MOBILE
        }
        val dataSaver = connectivity.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        return NetworkStatus(type, dataSaver)
    }
}
