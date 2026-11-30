package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.runtime.Composable

/** The platform's cast device picker: whether there's anything around to cast to, and opening it. */
internal class CastPicker(
    val devicesAround: Boolean,
    /** The system's picker: choose a device, or (while casting) change or stop it. */
    val open: () -> Unit,
)

/** Gives [content] this platform's picker, or null where casting isn't supported. */
@Composable
internal expect fun CastPickerHost(content: @Composable (CastPicker?) -> Unit)
