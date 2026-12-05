package uk.co.kilfeder.damask.podcasts.presentation.settings

import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.app.write

/**
 * Switching Autoplay, wherever it's switched: Settings › Listening, and Now Playing's top bar.
 * One device setting: off, an episode that reaches its end stops there.
 */
interface AutoplayIntents {
    fun onAutoplayChange(on: Boolean)
}

/** Writes on the app's scope, so leaving the screen straight after never loses the change. */
internal class AutoplaySetting(private val graph: AppGraph) : AutoplayIntents {
    override fun onAutoplayChange(on: Boolean) = graph.write(graph.scope) { graph.preferences.setAutoplay(on) }
}
