package uk.co.kilfeder.damask.podcasts.car

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.runBlocking
import uk.co.kilfeder.damask.podcasts.DamaskApplication
import uk.co.kilfeder.damask.podcasts.presentation.format.ArtworkFallback
import uk.co.kilfeder.damask.podcasts.ui.theme.GenreTonesLight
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
        val size = uri.getQueryParameter(SIZE)?.toIntOrNull()?.coerceIn(MIN_SIZE, MAX_SIZE) ?: MAX_SIZE
        val file = runBlocking { cached(context, path, size) } ?: return null
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private suspend fun cached(context: Context, path: String, size: Int): File? {
        val car = (context.applicationContext as DamaskApplication).graph.carArtwork
        val art = car.artwork(path) ?: return null
        val name = "${(art.url ?: "tile:${art.fallback}").hashCode().toUInt()}-$size.png"
        val file = File(File(context.cacheDir, DIRECTORY).apply { mkdirs() }, name)
        if (!file.exists()) {
            val bitmap = art.url?.let { car.artworkBytes(it) }?.let { scaled(it, size) } ?: tile(art.fallback, size)
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, QUALITY, it) }
        }
        return file
    }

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

    /** The phone's placeholder: the show's initials on its genre's colour. */
    private fun tile(fallback: ArtworkFallback, size: Int): Bitmap {
        val tones = GenreTonesLight.getValue(fallback.hue)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(tones.container.toArgb())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tones.onContainer.toArgb()
            textSize = size * INITIALS_SCALE
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val baseline = size / 2f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(fallback.initials, size / 2f, baseline, paint)
        return bitmap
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
        private const val MAX_SIZE = 1024
        private const val QUALITY = 100

        /** Initials take this share of the tile's side, as on the phone. */
        private const val INITIALS_SCALE = 0.32f

        fun uriOf(context: Context, path: String, size: Int): Uri = Uri.Builder()
            .scheme("content")
            .authority("${context.packageName}.artwork")
            .appendPath("art")
            .appendQueryParameter(PATH, path)
            .appendQueryParameter(SIZE, size.toString())
            .build()
    }
}
