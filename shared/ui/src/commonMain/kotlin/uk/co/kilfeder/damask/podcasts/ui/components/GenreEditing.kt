package uk.co.kilfeder.damask.podcasts.ui.components

import uk.co.kilfeder.damask.podcasts.presentation.genres.GenreEdits
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import androidx.compose.ui.unit.DpSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.genres.GenreHue
import uk.co.kilfeder.damask.podcasts.presentation.genres.ManagedGenreUi
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.category_new
import uk.co.kilfeder.damask.podcasts.ui.resources.category_rename_title
import uk.co.kilfeder.damask.podcasts.ui.resources.create
import uk.co.kilfeder.damask.podcasts.ui.resources.manage_colour
import uk.co.kilfeder.damask.podcasts.ui.resources.manage_delete
import uk.co.kilfeder.damask.podcasts.ui.resources.manage_options
import uk.co.kilfeder.damask.podcasts.ui.resources.manage_rename
import uk.co.kilfeder.damask.podcasts.ui.resources.save

/** Which genre sheet or dialog is open. */
internal sealed interface GenreEdit {
    data class Colour(val genre: ManagedGenreUi) : GenreEdit
    data class Rename(val genre: ManagedGenreUi) : GenreEdit
    data class Delete(val genre: ManagedGenreUi) : GenreEdit
    data class New(val hue: GenreHue) : GenreEdit
}

/** What's being edited on a screen; [GenreEditDialogs] shows it. */
@Stable
internal class GenreEditState {
    var open: GenreEdit? by mutableStateOf(null)
}

@Composable
internal fun rememberGenreEditState(): GenreEditState = remember { GenreEditState() }

/**
 * A genre's ⋮ (Manage genres rows, a genre's own page): Change colour, Rename, Delete. Not for
 * Uncategorised, which has none of these.
 */
@Composable
internal fun GenreMenu(
    genre: ManagedGenreUi,
    state: GenreEditState,
    modifier: Modifier = Modifier,
    target: DpSize = DpSize(Sizes.MinTouchTarget, Sizes.MinTouchTarget),
) {
    AnchoredMenu(
        anchor = { open ->
            RoomyIconButton(
                onClick = open,
                label = stringResource(Res.string.manage_options, genre.name),
                size = target,
            ) { Icon(Icons.Rounded.MoreVert, contentDescription = null) }
        },
        modifier = modifier,
    ) {
        Item(stringResource(Res.string.manage_colour), onClick = { state.open = GenreEdit.Colour(genre) })
        Item(stringResource(Res.string.manage_rename), onClick = { state.open = GenreEdit.Rename(genre) })
        Item(stringResource(Res.string.manage_delete), onClick = { state.open = GenreEdit.Delete(genre) })
    }
}

/**
 * The colour sheet, name dialog or delete dialog [state] has open, wired to [editor]. After a
 * delete, [onLeave]: a genre's own page closes.
 */
@Composable
internal fun GenreEditDialogs(state: GenreEditState, editor: GenreEdits, onLeave: () -> Unit = {}) {
    val close = { state.open = null }
    when (val open = state.open) {
        is GenreEdit.Colour -> GenreColourSheet(
            name = open.genre.name,
            selected = open.genre.hue,
            onDone = {
                editor.onColourChange(open.genre.id, it)
                close()
            },
            onDismiss = close,
        )
        is GenreEdit.Rename -> CategoryNameDialog(
            title = stringResource(Res.string.category_rename_title, open.genre.name),
            confirm = stringResource(Res.string.save),
            initial = open.genre.name,
            onConfirm = {
                editor.onRename(open.genre.id, it)
                close()
            },
            onDismiss = close,
        )
        is GenreEdit.Delete -> DeleteCategoryDialog(
            name = open.genre.name,
            showCount = open.genre.showCount,
            onConfirm = {
                editor.onDelete(open.genre.id)
                close()
                onLeave()
            },
            onDismiss = close,
        )
        is GenreEdit.New -> CategoryNameDialog(
            title = stringResource(Res.string.category_new),
            confirm = stringResource(Res.string.create),
            onConfirm = {
                editor.onCreate(it, open.hue)
                close()
            },
            onDismiss = close,
        )
        null -> Unit
    }
}
