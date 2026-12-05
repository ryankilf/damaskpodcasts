package uk.co.kilfeder.damask.podcasts.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import uk.co.kilfeder.damask.podcasts.presentation.format.ArtworkFallback
import uk.co.kilfeder.damask.podcasts.ui.theme.GenreTonesLight

/**
 * [Artwork]'s placeholder as a bitmap, for the car and notifications, which can't draw Compose:
 * the show's initials on its genre's colour, at the same scale as on the phone. Light tones,
 * as a car's screen is always drawn light.
 */
fun initialsTile(fallback: ArtworkFallback, size: Int): Bitmap {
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
