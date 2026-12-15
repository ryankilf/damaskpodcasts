package uk.co.kilfeder.damask.podcasts.presentation.downloads

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import uk.co.kilfeder.damask.podcasts.core.downloads.AudioTransfer

/** The kinds of network downloads tell apart (spec › Storage › Networks). */
enum class NetworkType { NONE, WIFI, MOBILE, ROAMING }

/** The network now; [dataSaver] = Data Saver (Android) or Low Data Mode (iOS) is on. */
data class NetworkStatus(val type: NetworkType, val dataSaver: Boolean = false)

/**
 * What each platform gives downloads: the network, the folder and its free space, the streaming
 * cache (temporary copies), and keeping the app alive while downloads run. The queue, the rules
 * and the transfers themselves are shared ([Downloads]).
 */
interface DownloadPlatform {
    /** false where downloads aren't built yet: no download buttons, nothing ever dimmed. */
    val available: Boolean get() = true

    val network: StateFlow<NetworkStatus>

    /** The app's own folder for downloads (removed on uninstall); created on first use. */
    val directory: String

    /** Bytes free where [directory] is. */
    fun freeBytes(): Long

    val cache: StreamingCache get() = NoStreamingCache

    /**
     * Downloads are waiting to run ([pending]) or not. Android keeps a foreground service going
     * meanwhile, so they carry on with the app closed.
     */
    fun onPendingChanged(pending: Boolean) = Unit
}

/** The player's streaming cache: an episode in it whole is a temporary copy. */
interface StreamingCache {
    /** Audio URLs that are whole in the cache, with their sizes in bytes. */
    val complete: StateFlow<Map<String, Long>>

    /** Looks again: after an episode is played through, or the cache is cleared. */
    fun refresh()

    /** Copies [url]'s whole cached audio to [path]; its size, or null if it's no longer whole. */
    suspend fun copyTo(url: String, path: String): Long?

    /** Clears these from the cache. */
    suspend fun remove(urls: Collection<String>)

    companion object {
        /** [copyTo] copies a chunk at a time, the size downloads use. */
        const val COPY_CHUNK_BYTES: Int = AudioTransfer.COPY_CHUNK_BYTES
    }
}

/** A platform with no streaming cache (desktop streams straight from FFmpeg for now). */
object NoStreamingCache : StreamingCache {
    override val complete: StateFlow<Map<String, Long>> = MutableStateFlow(emptyMap())

    override fun refresh() = Unit

    override suspend fun copyTo(url: String, path: String): Long? = null

    override suspend fun remove(urls: Collection<String>) = Unit
}

/** Where downloads aren't built yet (iOS): always online, nothing to download to. */
object NoDownloads : DownloadPlatform {
    override val available = false
    override val network: StateFlow<NetworkStatus> = MutableStateFlow(NetworkStatus(NetworkType.WIFI))
    override val directory = ""

    override fun freeBytes() = Long.MAX_VALUE
}
