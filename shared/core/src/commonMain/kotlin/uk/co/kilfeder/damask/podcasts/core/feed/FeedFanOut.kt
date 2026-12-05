package uk.co.kilfeder.damask.podcasts.core.feed

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * How many feeds are fetched at once, whether refreshing or importing: enough that a big library
 * is quick, few enough not to hammer one host (many shows share a CDN).
 */
const val FEED_CONCURRENCY = 8

/** [each] for every item, [concurrency] at a time; results in the items' order. */
internal suspend fun <T, R> Collection<T>.fetchEach(
    concurrency: Int = FEED_CONCURRENCY,
    each: suspend (T) -> R,
): List<R> = coroutineScope {
    val permits = Semaphore(concurrency)
    map { item -> async { permits.withPermit { each(item) } } }.awaitAll()
}
