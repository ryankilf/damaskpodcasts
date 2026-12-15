package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.runtime.Composable
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.setSingletonImageLoaderFactory
import coil3.intercept.Interceptor
import coil3.network.DeDupeConcurrentRequestStrategy
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.ImageResult
import coil3.request.crossfade
import io.ktor.client.HttpClient
import uk.co.kilfeder.damask.podcasts.presentation.format.ArtworkKey

/** Sets the image loader every [Artwork] uses, fetching through [httpClient]. Once, by the app. */
@OptIn(ExperimentalCoilApi::class)
@Composable
internal fun DamaskImageLoader(httpClient: HttpClient) {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            // One network request per image, however many rows ask for it at once: the rest wait,
            // then read it from the disk cache. (A show's cover sits behind every episode row on its
            // page while their own art loads, and they all ask at the same moment.)
            // And one download per picture, however many addresses a host publishes it at.
            .components {
                add(ArtworkKeyInterceptor)
                add(KtorNetworkFetcherFactory(httpClient, DeDupeConcurrentRequestStrategy()))
            }
            // Artwork fades in everywhere once it arrives (not for memory-cache hits, which are instant).
            .crossfade(true)
            .build()
    }
}

/**
 * Keys every image by [ArtworkKey]: the same picture at many per-episode addresses is
 * downloaded, cached and held in memory once. It sets the disk and memory cache keys before the
 * request runs, which is also what the image loader merges concurrent requests on.
 */
private object ArtworkKeyInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val key = (request.data as? String)?.let(ArtworkKey::of)
        if (key == null || request.diskCacheKey != null) return chain.proceed()
        val keyed = request.newBuilder().diskCacheKey(key).memoryCacheKey(key).build()
        return chain.withRequest(keyed).proceed()
    }
}
