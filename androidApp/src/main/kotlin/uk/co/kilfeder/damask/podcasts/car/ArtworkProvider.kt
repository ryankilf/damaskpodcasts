package uk.co.kilfeder.damask.podcasts.car

import uk.co.kilfeder.damask.podcasts.presentation.car.CarArtworkSource
import uk.co.kilfeder.damask.podcasts.presentation.car.CarIds
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.runBlocking
import uk.co.kilfeder.damask.podcasts.DamaskApplication
import uk.co.kilfeder.damask.podcasts.ui.components.initialsTile
import java.io.File

/**
 * Artwork for the car (design: Layout and artwork). The car can't fetch covers from the web
 * itself, so each row's artwork is `content://…artwork/art?p=<show/…>&s=<size>`: this provider
 * looks the picture up, fetches it once, scales it to the size the car asked for (never the
 * 3000 px original) and keeps it in the cache; a show without one gets the phone's initials
 * tile, drawn here. Read-only, and it only ever serves covers.
 */
class ArtworkProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String = "image/png"

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        if (mode != "r") return null
        val context = context ?: return null
        val path = uri.getQueryParameter(PATH) ?: return null
        val size = bounded(uri.getQueryParameter(SIZE)?.toIntOrNull()) ?: MAX_SIZE
        val (file, temporary) = runBlocking { cached(context, path, size) } ?: return null
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        // An open file stays readable once deleted: the car gets it, and nothing is left behind.
        if (temporary) file.delete()
        return descriptor
    }

    /** The picture's file, and whether it's temporary (delete once opened). */
    private suspend fun cached(context: Context, path: String, size: Int): Pair<File, Boolean>? {
        val car = (context.applicationContext as DamaskApplication).graph.carArtwork
        val art = car.artwork(path) ?: return null
        val name = "${(art.url ?: "tile:${art.fallback}").hashCode().toUInt()}-$size.png"
        val directory = File(context.cacheDir, DIRECTORY).apply { mkdirs() }
        val file = File(directory, name)
        if (file.exists()) return file to false
        val picture = art.url?.let { cover(car, it, size) }
        // A show with no cover keeps its tile. A cover that failed to download (offline, say)
        // gets the tile this once, from a file that's gone once the car has it, so the cover
        // is tried again next time rather than the tile being cached for good.
        val fetchFailed = picture == null && art.url != null
        val target = if (fetchFailed) File.createTempFile("tile", ".png", directory) else file
        val bitmap = picture ?: initialsTile(art.fallback, size)
        target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, QUALITY, it) }
        return target to fetchFailed
    }

    /** The cover at [url], fetched and scaled; null if it can't be had. */
    private suspend fun cover(car: CarArtworkSource, url: String, size: Int): Bitmap? =
        car.artworkBytes(url)?.let { scaled(it, size) }

    /** Decodes no larger than needed, then scales to [size] across. */
    private fun scaled(bytes: ByteArray, size: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= size) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = bounds.outWidth.takeIf { it > 0 }
            ?.let { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }
        return decoded?.let {
            val height = (it.height.toFloat() * size / it.width).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(it, size, height, true)
        }
    }

    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, s: String?, a: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<out String>?): Int = 0

    companion object {
        private const val PATH = "p"
        private const val SIZE = "s"
        private const val DIRECTORY = "car-art"
        private const val MIN_SIZE = 64

        /** The car's art when it doesn't ask for a size (design: the 256 px copy). */
        private const val DEFAULT_SIZE = 256

        /** Never more than this, whatever the car asks (design: the 1024 px copy at most). */
        private const val MAX_SIZE = 1024

        /** The playing episode's cover: big enough for a car's or lock screen's player. */
        private const val NOW_PLAYING_SIZE = 512
        private const val QUALITY = 100

        /** A size the provider will draw: [size] kept between [MIN_SIZE] and [MAX_SIZE]; null stays null. */
        private fun bounded(size: Int?): Int? = size?.coerceIn(MIN_SIZE, MAX_SIZE)

        /** [path]'s picture at [size] px, within bounds; [DEFAULT_SIZE] when the car didn't ask (null). */
        fun uriOf(context: Context, path: String, size: Int?): Uri = Uri.Builder()
            .scheme("content")
            .authority("${context.packageName}.artwork")
            .appendPath("art")
            .appendQueryParameter(PATH, path)
            .appendQueryParameter(SIZE, (bounded(size) ?: DEFAULT_SIZE).toString())
            .build()

        /**
         * The cover of the show a media ID ("showId/guid") belongs to, for the playing episode: a
         * car can't fetch it from the web, and the lock screen and notification read it the same way.
         */
        fun nowPlaying(context: Context, mediaId: String): Uri =
            uriOf(context, CarIds.episodeArtwork(mediaId), NOW_PLAYING_SIZE)
    }
}
