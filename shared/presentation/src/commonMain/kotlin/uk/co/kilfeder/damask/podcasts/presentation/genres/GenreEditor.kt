package uk.co.kilfeder.damask.podcasts.presentation.genres

import kotlinx.coroutines.launch
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph

/**
 * Changing a genre: its colour, its name, deleting it (its shows move to Uncategorised), or
 * making a new one. Manage genres and a genre's own page both offer these (by [GenreEditor]).
 */
interface GenreEdits {
    fun onColourChange(id: String, hue: GenreHue)
    fun onRename(id: String, name: String)
    fun onDelete(id: String)
    fun onCreate(name: String, hue: GenreHue)
}

/**
 * The one implementation of [GenreEdits], which ViewModels delegate to. Writes run on the app's
 * scope, not the screen's, so deleting a genre from its own page finishes after the page closes.
 */
internal class GenreEditor(private val graph: AppGraph) : GenreEdits {
    override fun onColourChange(id: String, hue: GenreHue) {
        val colour = hue.toColour() ?: return
        write { graph.genres.setColour(CategoryId(id), colour) }
    }

    override fun onRename(id: String, name: String) {
        if (name.isBlank()) return
        write { graph.genres.rename(CategoryId(id), name) }
    }

    override fun onDelete(id: String) = write { graph.genres.delete(CategoryId(id)) }

    override fun onCreate(name: String, hue: GenreHue) = create(name, hue) {}

    /**
     * Makes a genre, then hands its id to [then] in the same write: a show's genre sheet moves the
     * show into it. A blank name, or a hue with no colour, makes nothing.
     */
    fun create(name: String, hue: GenreHue, then: (CategoryId) -> Unit) {
        val colour = hue.toColour() ?: return
        if (name.isBlank()) return
        write { then(graph.genres.create(name, colour)) }
    }

    private fun write(block: () -> Unit) {
        graph.scope.launch { graph.onDb(block) }
    }
}
