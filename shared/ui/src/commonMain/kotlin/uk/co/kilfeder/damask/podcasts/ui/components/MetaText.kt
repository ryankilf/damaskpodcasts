package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.row_meta

/**
 * Parts of a meta line joined with the app's one separator ("History · 4 shows"), through
 * `row_meta`; missing parts are left out. The car and notifications use `row_meta` too.
 */
@Composable
internal fun metaLine(parts: List<String?>): String {
    var line: String? = null
    for (part in parts.filterNotNull()) {
        line = line?.let { stringResource(Res.string.row_meta, it, part) } ?: part
    }
    return line.orEmpty()
}

@Composable
internal fun metaLine(vararg parts: String?): String = metaLine(parts.toList())
