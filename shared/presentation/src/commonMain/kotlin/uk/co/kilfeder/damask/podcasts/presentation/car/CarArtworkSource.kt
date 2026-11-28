package uk.co.kilfeder.damask.podcasts.presentation.car

import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.core.model.ShowId
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.app.freshRotation
import uk.co.kilfeder.damask.podcasts.presentation.format.ArtworkFallback
import uk.co.kilfeder.damask.podcasts.presentation.genres.covers
import uk.co.kilfeder.damask.podcasts.presentation.genres.hueOf

/** Pictures for the car's rows: a show's cover, or a genre's next show's (design: Layout and artwork). */
class CarArtworkSource internal constructor(private val graph: AppGraph) {
    /** A row's picture, by the path in [CarItem.artworkPath]. */
    suspend fun artwork(path: String): CarArtwork? {
        val rotation = graph.freshRotation()
        val library = rotation.library
        val parts = path.split('/')
        return when (parts.firstOrNull()) {
            "show" -> library.showsById[ShowId(parts.getOrNull(1).orEmpty())]
                ?.let { CarArtwork(it.imageUrl, ArtworkFallback.of(it.title, library.hueOf(it))) }
            "genre" -> rotation.covers(CategoryId(parts.getOrNull(1).orEmpty())).firstOrNull()
                ?.let { CarArtwork(it.url, it.fallback) }
            else -> null
        }
    }

    /** The picture at [url], for the car (null if it can't be fetched: the initials tile shows). */
    suspend fun artworkBytes(url: String): ByteArray? = try {
        val response = graph.imageHttpClient.get(url)
        if (response.status.isSuccess()) response.readRawBytes() else null
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        // Any failure shows the initials tile instead; the car doesn't need the reason.
        null
    }
}
