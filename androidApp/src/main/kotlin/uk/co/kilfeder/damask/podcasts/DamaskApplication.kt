package uk.co.kilfeder.damask.podcasts

import android.app.Application
import uk.co.kilfeder.damask.podcasts.downloads.AndroidDownloads
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.playback.Media3Engine
import uk.co.kilfeder.damask.podcasts.presentation.app.create

/** Holds the one [AppGraph] for the process, and its player (the video picture draws from it). */
class DamaskApplication : Application() {
    val engine: Media3Engine by lazy { Media3Engine(this) }
    val graph: AppGraph by lazy { AppGraph.create(this, AndroidDownloads(this)) { engine } }
}
