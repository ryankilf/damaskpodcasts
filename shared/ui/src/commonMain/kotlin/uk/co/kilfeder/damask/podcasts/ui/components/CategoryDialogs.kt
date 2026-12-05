package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.category_delete_body
import uk.co.kilfeder.damask.podcasts.ui.resources.category_delete_empty
import uk.co.kilfeder.damask.podcasts.ui.resources.category_delete_title
import uk.co.kilfeder.damask.podcasts.ui.resources.category_name
import uk.co.kilfeder.damask.podcasts.ui.resources.manage_delete

/** Asks for a category's name: creating one ([confirm] "Create") or renaming one ("Save"). */
@Composable
internal fun CategoryNameDialog(
    title: String,
    confirm: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    initial: String = "",
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(Res.string.category_name)) },
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text(confirm) }
        },
        dismissButton = { CancelButton(onDismiss) },
        modifier = modifier,
    )
}

/** Deleting a category moves its shows to Uncategorised, so it asks first and says so. */
@Composable
internal fun DeleteCategoryDialog(
    name: String,
    showCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ConfirmDialog(
        title = stringResource(Res.string.category_delete_title, name),
        body = if (showCount == 0) {
            stringResource(Res.string.category_delete_empty)
        } else {
            pluralStringResource(Res.plurals.category_delete_body, showCount, showCount)
        },
        confirm = stringResource(Res.string.manage_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}
