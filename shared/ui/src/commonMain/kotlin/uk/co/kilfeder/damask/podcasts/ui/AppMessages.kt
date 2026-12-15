package uk.co.kilfeder.damask.podcasts.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.app.AppIntents
import uk.co.kilfeder.damask.podcasts.presentation.app.AppMessage
import uk.co.kilfeder.damask.podcasts.ui.components.LocalShowMessage
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.cast_resume_here
import uk.co.kilfeder.damask.podcasts.ui.resources.cast_stopped
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_deleted
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_stopped_asking
import uk.co.kilfeder.damask.podcasts.ui.resources.show_unsubscribed
import uk.co.kilfeder.damask.podcasts.ui.resources.show_unsubscribed_untitled
import uk.co.kilfeder.damask.podcasts.ui.resources.shows_added
import uk.co.kilfeder.damask.podcasts.ui.resources.undo

/**
 * The shell's snackbars: words each [AppMessage], with its button (Undo, Resume here) where it
 * has one, and reports back when it's shown and when it's closed.
 */
@Composable
internal fun ShowMessages(
    message: AppMessage?,
    snackbars: SnackbarHostState,
    intents: AppIntents,
) {
    val messageShown by rememberUpdatedState(intents::onMessageShown)
    val messageClosed by rememberUpdatedState(intents::onMessageClosed)
    // Above the return: it must stay when the message clears.
    val scope = rememberCoroutineScope()
    message ?: return
    val text = when (message) {
        is AppMessage.ShowsAdded -> pluralStringResource(Res.plurals.shows_added, message.count, message.count)
        is AppMessage.Unsubscribed -> if (message.title.isBlank()) {
            stringResource(Res.string.show_unsubscribed_untitled)
        } else {
            stringResource(Res.string.show_unsubscribed, message.title)
        }
        is AppMessage.CastStopped -> stringResource(Res.string.cast_stopped, message.at)
        is AppMessage.StoppedAskingAboutMobileData -> stringResource(Res.string.dl_stopped_asking)
        is AppMessage.DownloadsDeleted -> pluralStringResource(Res.plurals.dl_deleted, message.count, message.count)
    }
    val action = when (message) {
        is AppMessage.ShowsAdded -> null
        is AppMessage.Unsubscribed, is AppMessage.StoppedAskingAboutMobileData, is AppMessage.DownloadsDeleted ->
            stringResource(Res.string.undo)
        is AppMessage.CastStopped -> stringResource(Res.string.cast_resume_here)
    }
    LaunchedEffect(message) {
        // Shown in the shell's scope: marking it shown clears it, which ends this effect, and
        // the snackbar (with its Undo) must outlive that.
        scope.launch {
            // A message with a button stays long enough to use it.
            val duration = if (action == null) SnackbarDuration.Short else SnackbarDuration.Long
            // The snackbar's outcome is the only clock: Undo works while it shows, and anything
            // else (timed out, swiped away, or never finished) lets the change go ahead.
            var result = SnackbarResult.Dismissed
            try {
                result = snackbars.showSnackbar(text, actionLabel = action, duration = duration)
            } finally {
                messageClosed(message, result == SnackbarResult.ActionPerformed)
            }
        }
        messageShown()
    }
}

/** A plain message in [snackbars], with no button: what the shell provides as [LocalShowMessage]. */
@Composable
internal fun rememberShowMessage(snackbars: SnackbarHostState): (String) -> Unit {
    val scope = rememberCoroutineScope()
    return remember(snackbars, scope) {
        { text -> scope.launch { snackbars.showSnackbar(text) } }
    }
}
