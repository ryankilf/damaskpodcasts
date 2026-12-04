package uk.co.kilfeder.damask.podcasts.downloads

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.SimpleCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uk.co.kilfeder.damask.podcasts.playback.AudioCache
import uk.co.kilfeder.damask.podcasts.presentation.downloads.StreamingCache
import java.io.File
import java.io.IOException

/**
 * Temporary copies (spec › Storage): audio that streaming left whole in the player's cache. The
 * cache is keyed by the enclosure URL as the feed gives it, so its keys are episodes' audio URLs.
 */
@OptIn(UnstableApi::class)
internal class CachedAudio(private val context: Context) : StreamingCache {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cache: SimpleCache get() = AudioCache.cache(context)
    private val _complete = MutableStateFlow<Map<String, Long>>(emptyMap())
    override val complete: StateFlow<Map<String, Long>> = _complete.asStateFlow()

    init {
        refresh()
    }

    override fun refresh() {
        scope.launch {
            _complete.value = cache.keys.mapNotNull { key ->
                val length = ContentMetadata.getContentLength(cache.getContentMetadata(key))
                if (length > 0 && cache.isCached(key, 0, length)) key to length else null
            }.toMap()
        }
    }

    override suspend fun copyTo(url: String, path: String): Long? = withContext(Dispatchers.IO) {
        val length = _complete.value[url] ?: return@withContext null
        // No upstream: it reads the cache or fails, never the network.
        val source = CacheDataSource(cache, null)
        try {
            source.open(DataSpec.Builder().setUri(url).setKey(url).build())
            File(path).outputStream().use { out ->
                val buffer = ByteArray(BUFFER_BYTES)
                while (true) {
                    val read = source.read(buffer, 0, buffer.size)
                    if (read == C.RESULT_END_OF_INPUT) break
                    out.write(buffer, 0, read)
                }
            }
            length.takeIf { File(path).length() == it }
        } catch (_: IOException) {
            File(path).delete()
            null
        } finally {
            source.close()
        }
    }

    override suspend fun remove(urls: Collection<String>) {
        withContext(Dispatchers.IO) { urls.forEach(cache::removeResource) }
        refresh()
    }

    private companion object {
        const val BUFFER_BYTES = 64 * 1024
    }
}
