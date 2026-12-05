package uk.co.kilfeder.damask.podcasts.ui.components

import uk.co.kilfeder.damask.podcasts.ui.theme.Alphas
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.resources.stringResource
import uk.co.kilfeder.damask.podcasts.presentation.playback.CastTarget
import uk.co.kilfeder.damask.podcasts.ui.resources.Res
import uk.co.kilfeder.damask.podcasts.ui.resources.cast_button
import uk.co.kilfeder.damask.podcasts.ui.resources.cast_casting_to
import uk.co.kilfeder.damask.podcasts.ui.resources.cast_connecting
import uk.co.kilfeder.damask.podcasts.ui.resources.cast_connecting_to
import uk.co.kilfeder.damask.podcasts.ui.theme.DamaskTextStyles
import uk.co.kilfeder.damask.podcasts.ui.theme.Motion
import uk.co.kilfeder.damask.podcasts.ui.theme.Sizes

/**
 * Now Playing's cast button (design hand-off › NowPlayingPane, Chromecast): the cast icon, with
 * the device's name beside it while casting, or "Connecting…" while it connects. Hidden when
 * there's nothing around to cast to, or the platform can't cast.
 */
@Composable
internal fun CastButton(target: CastTarget?, modifier: Modifier = Modifier) {
    CastPickerHost { picker ->
        if (picker != null && (picker.devicesAround || target != null)) {
            CastControl(target, picker.open, modifier)
        }
    }
}

@Composable
private fun CastControl(target: CastTarget?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val connecting = target?.connecting == true
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        if (target != null) CastStatus(target)
        IconButton(onClick = onClick) {
            Icon(
                imageVector = if (target == null || connecting) Icons.Rounded.Cast else Icons.Rounded.CastConnected,
                contentDescription = castLabel(target),
                tint = if (target == null) colors.onSurfaceVariant else colors.primary,
                modifier = if (connecting) Modifier.pulsing() else Modifier,
            )
        }
    }
}

/** What the button does, for screen readers: cast, or where it's connecting or casting to. */
@Composable
private fun castLabel(target: CastTarget?): String = when {
    target == null -> stringResource(Res.string.cast_button)
    target.connecting -> stringResource(Res.string.cast_connecting_to, target.device)
    else -> stringResource(Res.string.cast_casting_to, target.device)
}

/** "Connecting…", or the device's name while casting (the button's label already names it). */
@Composable
private fun CastStatus(target: CastTarget) {
    if (target.connecting) {
        Text(
            text = stringResource(Res.string.cast_connecting),
            style = DamaskTextStyles.Label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    } else {
        Text(
            text = target.device,
            style = DamaskTextStyles.Label,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = Sizes.CastDeviceNameMaxWidth).clearAndSetSemantics {},
        )
    }
}

/** Fades down and back while a device connects. */
@Composable
private fun Modifier.pulsing(): Modifier {
    val alpha by rememberInfiniteTransition().animateFloat(
        initialValue = 1f,
        targetValue = Alphas.CastPulseMin,
        animationSpec = infiniteRepeatable(
            animation = tween(Motion.CAST_PULSE_MS / 2, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
    )
    return graphicsLayer { this.alpha = alpha }
}
