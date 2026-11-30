package uk.co.kilfeder.damask.podcasts.ui.screens

import uk.co.kilfeder.damask.podcasts.presentation.genres.nameOf
import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.Button
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.readString
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.app.AppGraph
import uk.co.kilfeder.damask.podcasts.presentation.genres.CategoryOptionUi
import uk.co.kilfeder.damask.podcasts.presentation.importer.ImportRowUi
import uk.co.kilfeder.damask.podcasts.presentation.importer.ImportUiState
import uk.co.kilfeder.damask.podcasts.presentation.importer.LatestShowUi
import uk.co.kilfeder.damask.podcasts.presentation.importer.ImportViewModel
import uk.co.kilfeder.damask.podcasts.ui.components.Artwork
import uk.co.kilfeder.damask.podcasts.ui.components.LatestShowCard
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.import_body
import uk.co.kilfeder.damask.podcasts.ui.resources.import_category
import uk.co.kilfeder.damask.podcasts.ui.resources.import_choose
import uk.co.kilfeder.damask.podcasts.ui.resources.import_confirm
import uk.co.kilfeder.damask.podcasts.ui.resources.import_failed
import uk.co.kilfeder.damask.podcasts.ui.resources.import_problem
import uk.co.kilfeder.damask.podcasts.ui.resources.import_reading
import uk.co.kilfeder.damask.podcasts.ui.resources.import_review_body
import uk.co.kilfeder.damask.podcasts.ui.resources.import_review_title
import uk.co.kilfeder.damask.podcasts.ui.resources.import_start_again
import uk.co.kilfeder.damask.podcasts.ui.resources.import_all_shows
import uk.co.kilfeder.damask.podcasts.ui.resources.import_subscribing
import uk.co.kilfeder.damask.podcasts.ui.resources.import_title
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

/** Import: choose an OPML file, confirm or change each show's category, subscribe. */
@Composable
internal fun ImportScreen(
    graph: AppGraph,
    onFinish: (count: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ImportViewModel = viewModel { graph.importViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Finished: hand over to the app (Home plus a snackbar) and reset for next time.
    val finish by rememberUpdatedState(onFinish)
    (state as? ImportUiState.Done)?.let { done ->
        LaunchedEffect(done) {
            finish(done.count)
            viewModel.onStartAgain()
        }
    }
    val scope = rememberCoroutineScope()
    val picker = rememberFilePickerLauncher(type = FileKitType.File("opml", "xml")) { file ->
        if (file != null) scope.launch { viewModel.onFileChosen(file.readString()) }
    }
    ImportContent(
        state = state,
        onChooseFile = { picker.launch() },
        onCategoryChange = viewModel::onCategoryChanged,
        onSelectionChange = viewModel::onSelectionChanged,
        onSelectAllChange = viewModel::onSelectAllChanged,
        onConfirm = viewModel::onConfirm,
        onStartAgain = viewModel::onStartAgain,
        modifier = modifier,
    )
}

@Composable
private fun ImportContent(
    state: ImportUiState,
    onChooseFile: () -> Unit,
    onCategoryChange: (Int, String) -> Unit,
    onSelectionChange: (Int, Boolean) -> Unit,
    onSelectAllChange: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onStartAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        ImportUiState.ChooseFile -> Message(
            title = stringResource(Res.string.import_title),
            body = stringResource(Res.string.import_body),
            action = stringResource(Res.string.import_choose),
            onAction = onChooseFile,
            modifier = modifier,
        )
        is ImportUiState.Reading ->
            Working(
                label = stringResource(Res.string.import_reading, state.done, state.total),
                done = state.done,
                total = state.total,
                latest = state.latest,
                modifier = modifier,
            )
        is ImportUiState.Review -> Review(
            state = state,
            onCategoryChange = onCategoryChange,
            onSelectionChange = onSelectionChange,
            onSelectAllChange = onSelectAllChange,
            onConfirm = onConfirm,
            modifier = modifier,
        )
        is ImportUiState.Subscribing ->
            Working(
                label = stringResource(Res.string.import_subscribing, state.done, state.total),
                done = state.done,
                total = state.total,
                latest = state.latest,
                modifier = modifier,
            )
        // Momentary: the app leaves this screen as soon as it sees Done.
        is ImportUiState.Done -> Unit
        is ImportUiState.Failed -> Message(
            title = stringResource(Res.string.import_failed),
            action = stringResource(Res.string.import_start_again),
            onAction = onStartAgain,
            modifier = modifier,
        )
    }
}

@Composable
private fun Message(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Space4),
        modifier = modifier.fillMaxSize().padding(Spacing.Space6),
    ) {
        Text(title, style = DamaskTextStyles.TitleLarge, modifier = Modifier.semantics { heading() })
        body?.let { Text(it, style = DamaskTextStyles.Body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        action?.let { Button(onClick = onAction) { Text(it) } }
    }
}

/** A determinate bar once the total is known (before then, an indeterminate one). */
/**
 * Reading feeds or saving shows: the latest show's cover, then progress. Covers slide in and out
 * at this screen's edges, never over the navigation rail beside it.
 */
@Composable
private fun Working(label: String, done: Int, total: Int, latest: LatestShowUi?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().clipToBounds()) {
        LatestShowCard(latest, Modifier.weight(1f).fillMaxWidth().padding(Spacing.Space4))
        Progress(label = label, done = done, total = total, modifier = Modifier.fillMaxWidth(), fill = false)
    }
}

@Composable
private fun Progress(label: String, done: Int, total: Int, modifier: Modifier = Modifier, fill: Boolean = true) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Space4, Alignment.CenterVertically),
        modifier = (if (fill) modifier.fillMaxSize() else modifier).padding(Spacing.Space6),
    ) {
        if (total > 0) {
            LinearProgressIndicator(progress = { done.toFloat() / total }, modifier = Modifier.fillMaxWidth())
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        Text(label, style = DamaskTextStyles.Body)
    }
}

@Composable
private fun Review(
    state: ImportUiState.Review,
    onCategoryChange: (Int, String) -> Unit,
    onSelectionChange: (Int, Boolean) -> Unit,
    onSelectAllChange: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f)) {
            item(key = "intro") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Spacing.Space2),
                    modifier = Modifier.padding(Spacing.Space4),
                ) {
                    Text(
                        text = stringResource(Res.string.import_review_title),
                        style = DamaskTextStyles.TitleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(Res.string.import_review_body),
                        style = DamaskTextStyles.Body,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "select-all") { SelectAll(state, onSelectAllChange) }
            items(state.rows, key = { it.index }) { row ->
                ImportRow(
                    row = row,
                    categories = state.categories,
                    onCategoryChange = { onCategoryChange(row.index, it) },
                    onSelectionChange = { onSelectionChange(row.index, it) },
                )
            }
        }
        Box(Modifier.fillMaxWidth().padding(Spacing.Space4)) {
            Button(onClick = onConfirm, enabled = state.selectedCount > 0, modifier = Modifier.fillMaxWidth()) {
                Text(pluralStringResource(Res.plurals.import_confirm, state.selectedCount, state.selectedCount))
            }
        }
    }
}

@Composable
private fun ImportRow(
    row: ImportRowUi,
    categories: List<CategoryOptionUi>,
    onCategoryChange: (String) -> Unit,
    onSelectionChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The whole row toggles; the category button inside keeps its own tap.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Space2),
        modifier = modifier
            .toggleable(value = row.selected, role = Role.Checkbox, onValueChange = onSelectionChange)
            .heightIn(min = Sizes.RowMinHeight)
            .padding(start = Spacing.Space4, end = Spacing.Space4, top = Spacing.Space2, bottom = Spacing.Space2),
    ) {
        Checkbox(checked = row.selected, onCheckedChange = null)
        Artwork(row.artworkUrl, row.fallback)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.Space1)) {
            Text(row.title, style = DamaskTextStyles.Title, maxLines = 2)
            row.problem?.let {
                Text(
                    text = stringResource(Res.string.import_problem, it),
                    style = DamaskTextStyles.BodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            RowCategoryButton(row, categories, onCategoryChange)
        }
    }
}

/** Ticks every show, or unticks them all when every show is already ticked. */
@Composable
private fun SelectAll(
    state: ImportUiState.Review,
    onSelectAllChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val toggle = when {
        state.allSelected -> ToggleableState.On
        state.selectedCount == 0 -> ToggleableState.Off
        else -> ToggleableState.Indeterminate
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Space2),
        modifier = modifier
            .fillMaxWidth()
            .triStateToggleable(
                state = toggle,
                role = Role.Checkbox,
                onClick = { onSelectAllChange(!state.allSelected) },
            )
            .heightIn(min = Sizes.MinTouchTarget)
            .padding(horizontal = Spacing.Space4),
    ) {
        TriStateCheckbox(state = toggle, onClick = null)
        Text(stringResource(Res.string.import_all_shows), style = DamaskTextStyles.Title)
    }
}

@Composable
private fun RowCategoryButton(
    row: ImportRowUi,
    categories: List<CategoryOptionUi>,
    onCategoryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = categories.nameOf(row.categoryId)
    val description = stringResource(Res.string.import_category, row.title, current)
    CategoryPicker(row.title, categories, row.categoryId, onCategoryChange) { open ->
        OutlinedButton(onClick = open, modifier = modifier.semantics { contentDescription = description }) {
            Text(current)
        }
    }
}
