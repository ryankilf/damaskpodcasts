package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.DownloadDone
import uk.co.kilfeder.damask.podcasts.presentation.downloads.RowSelection
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_row_unplayable
import uk.co.kilfeder.damask.podcasts.ui.resources.dl_select_already
import uk.co.kilfeder.damask.podcasts.ui.theme.genreTones
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import uk.co.kilfeder.damask.podcasts.ui.resources.show_plays_next
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Videocam
import uk.co.kilfeder.damask.podcasts.ui.resources.row_has_video
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.episodes.EpisodeRowUi
import uk.co.kilfeder.damask.podcasts.presentation.playback.PlaySource
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.row_played
import uk.co.kilfeder.damask.podcasts.ui.resources.row_show_prefix
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes
import uk.co.kilfeder.damask.podcasts.ui.theme.Spacing

/**
 * A highlighted row's colour. On the page, secondary-container (design hand-off). On the In
 * progress panel, which is primary-container with most of it see-through ([panelColor]), the same
 * colour at full strength: one colour, so the highlighted row is always the stronger one in every
 * scheme (two different container tones can swap places with wallpaper colours).
 */
@Composable
private fun highlightOn(background: Color): Color {
    val colors = MaterialTheme.colorScheme
    val onPage = background == colors.surface || background == colors.surfaceContainerLow
    return if (onPage) {
        colors.secondaryContainer
    } else {
        colors.primaryContainer
    }
}

/** A played episode's artwork on a show page (design hand-off › Show). */
private const val DIMMED_ART_ALPHA = 0.5f

/**
 * One episode (design hand-off › EpisodeRow): artwork, two-line title, "show · time" with the
 * exact value on long press, and a progress ring once started.
 *
 * Tapping the row plays and opens the episode ([onClick]); the button in the ring plays or pauses
 * it in place ([onPlayPause], [RowPlayButton]). With [swipeLabel] set, swiping the row
 * away (or the matching accessibility action) calls [onSwipe]: Mark played in queues, Mark
 * unplayed in Played.
 *
 * With [dimPlayed] (a show's page), played episodes are dimmed, read "Played · 52 min", and get a
 * replay button instead of the ring.
 */
@Composable
internal fun EpisodeRow(
    row: EpisodeRowUi,
    playing: Boolean,
    onClick: () -> Unit,
    onPlayPause: () -> Unit,
    modifier: Modifier = Modifier,
    swipeLabel: String? = null,
    onSwipe: () -> Unit = {},
    background: Color = MaterialTheme.colorScheme.surface,
    dimPlayed: Boolean = false,
    stripe: Boolean = false,
    /** In place of the play button (the Downloads list's cancel, delete and Keep). */
    end: (@Composable () -> Unit)? = null,
) {
    val stripeColor = if (stripe) genreTones(row.genreHue).stripe else null
    if (swipeLabel == null) {
        RowContent(row, playing, onClick, onPlayPause, modifier, dimPlayed && row.played, stripeColor, end)
        return
    }
    val state = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onSwipe() },
        backgroundContent = { SwipeBackground(swipeLabel) },
        modifier = modifier.semantics {
            customActions = listOf(CustomAccessibilityAction(swipeLabel) { onSwipe(); true })
        },
    ) {
        // Opaque over the swipe background; [background] matches what the row sits on.
        RowContent(row, playing, onClick, onPlayPause, Modifier.background(background), stripe = stripeColor)
    }
}

/**
 * An episode in a list: [player] plays or pauses it in place, starting it from [source]; tapping
 * the row opens it ([onClick]). The open one is highlighted, as selected genres and shows are, and
 * so is the one the page's big button will play ([playsNext]).
 * Every episode list uses this.
 */
@Composable
internal fun EpisodeRow(
    row: EpisodeRowUi,
    player: RowPlayer,
    source: PlaySource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    swipeLabel: String? = null,
    onSwipe: () -> Unit = {},
    background: Color = MaterialTheme.colorScheme.surface,
    dimPlayed: Boolean = false,
    playsNext: Boolean = false,
    stripe: Boolean = false,
) {
    val opened = player.isOpened(row.id)
    // Highlights run full width, so the row lines up with the rows around it.
    val tint = if (opened || playsNext) highlightOn(background) else background
    val playsNextLabel = stringResource(Res.string.show_plays_next)
    EpisodeRow(
        row = row,
        playing = player.isPlaying(row.id),
        onClick = onClick,
        onPlayPause = { player.playPause(row.id, source) },
        modifier = if (opened || playsNext) {
            modifier.background(tint).semantics {
                selected = opened
                if (playsNext) stateDescription = playsNextLabel
            }
        } else {
            modifier
        },
        swipeLabel = swipeLabel,
        onSwipe = onSwipe,
        background = tint,
        dimPlayed = dimPlayed,
        stripe = stripe,
    )
}

@Composable
private fun RowContent(
    row: EpisodeRowUi,
    playing: Boolean,
    onClick: () -> Unit,
    onPlayPause: () -> Unit,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    stripe: Color? = null,
    end: (@Composable () -> Unit)? = null,
) {
    val unplayableLabel = stringResource(Res.string.dl_row_unplayable)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Space3),
        modifier = modifier
            .then(if (stripe != null) Modifier.genreStripe(stripe) else Modifier)
            .then(selectableOrClickable(row.selection, onClick))
            .unplayable(row.unplayable, unplayableLabel)
            .heightIn(min = Sizes.RowMinHeight)
            .padding(horizontal = Spacing.Space4, vertical = Spacing.Space2),
    ) {
        Artwork(row.artworkUrl, row.fallback, Modifier.alpha(if (dimmed) DIMMED_ART_ALPHA else 1f))
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Space1),
            modifier = Modifier.weight(1f),
        ) {
            row.genre?.let { GenreChip(it, row.genreHue) }
            Text(
                text = row.title,
                style = DamaskTextStyles.Title,
                color = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            MetaLine(row, played = dimmed)
        }
        RowEnd(row, playing, onPlayPause, dimmed, end)
    }
}

/** The row's end: [end] if given, the checkbox while choosing, else replay or play. */
@Composable
private fun RowEnd(
    row: EpisodeRowUi,
    playing: Boolean,
    onPlayPause: () -> Unit,
    dimmed: Boolean,
    end: (@Composable () -> Unit)?,
) {
    val selection = row.selection
    when {
        end != null -> end()
        selection != null -> SelectionMark(selection)
        dimmed -> ReplayButton(row, onPlayPause)
        else -> RowPlayButton(row, playing, if (row.unplayable) ({}) else onPlayPause)
    }
}

/** Offline with no copy here: dimmed, and it says why (spec › Storage › Offline). */
private fun Modifier.unplayable(unplayable: Boolean, label: String): Modifier =
    if (unplayable) alpha(UNPLAYABLE_ALPHA).semantics { stateDescription = label } else this

/** Unplayable rows (offline, nothing on the device), as drawn: 38%. */
private const val UNPLAYABLE_ALPHA = 0.38f

/** Selecting, tapping a row ticks it (a checkbox); otherwise it opens the episode. */
private fun selectableOrClickable(selection: RowSelection?, onClick: () -> Unit): Modifier = when (selection) {
    null -> Modifier.clickable(role = Role.Button, onClick = onClick)
    RowSelection.TICKED, RowSelection.UNTICKED -> Modifier.toggleable(
        value = selection == RowSelection.TICKED,
        role = Role.Checkbox,
        onValueChange = { onClick() },
    )
    RowSelection.DOWNLOADED, RowSelection.UNAVAILABLE -> Modifier
}

/** A row's end while selecting: its checkbox, or a greyed tick when it's already downloaded. */
@Composable
private fun SelectionMark(selection: RowSelection, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (icon, tint, label) = when (selection) {
        RowSelection.TICKED -> Triple(Icons.Rounded.CheckBox, colors.primary, null)
        RowSelection.UNTICKED -> Triple(Icons.Rounded.CheckBoxOutlineBlank, colors.onSurfaceVariant, null)
        RowSelection.DOWNLOADED -> Triple(
            Icons.Rounded.DownloadDone,
            colors.onSurfaceVariant.copy(alpha = UNPLAYABLE_ALPHA),
            stringResource(Res.string.dl_select_already),
        )
        RowSelection.UNAVAILABLE -> return
    }
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(Sizes.MinTouchTarget)) {
        Icon(icon, contentDescription = label, tint = tint)
    }
}

/** "Show · 32 min left": the show name truncates first, so the time always stays visible. */
@Composable
private fun MetaLine(row: EpisodeRowUi, modifier: Modifier = Modifier, played: Boolean = false) {
    val time = row.length ?: row.published
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val first = if (played) stringResource(Res.string.row_played) else row.showTitle
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(Res.string.row_show_prefix, first),
            style = DamaskTextStyles.BodySmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        ExactValueText(value = time, style = DamaskTextStyles.Time, color = color)
        if (row.hasVideo) {
            Icon(
                imageVector = Icons.Rounded.Videocam,
                contentDescription = stringResource(Res.string.row_has_video),
                tint = color,
                modifier = Modifier.padding(start = Spacing.Space1).size(Sizes.RowVideoBadge),
            )
        }
        DownloadMark(row.download, tint = color, modifier = Modifier.padding(start = Spacing.Space1))
    }
}

@Composable
private fun SwipeBackground(label: String, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.CenterEnd,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = Spacing.Space6),
    ) {
        Icon(
            imageVector = Icons.Rounded.Done,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

/** A genre-queue row's 4dp leading stripe in its genre colour (design hand-off › EpisodeRow). */
private fun Modifier.genreStripe(color: Color): Modifier = drawBehind {
    val width = Sizes.GenreStripeWidth.toPx()
    val inset = Sizes.GenreStripeInsetStart.toPx()
    val x = if (layoutDirection == LayoutDirection.Ltr) inset else size.width - inset - width
    val top = Sizes.GenreStripeInsetVertical.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(x, top),
        size = Size(width, size.height - top * 2),
        cornerRadius = CornerRadius(width / 2),
    )
}
