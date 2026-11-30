package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.runtime.Composable

/** No casting on desktop. */
@Composable
internal actual fun CastPickerHost(content: @Composable (CastPicker?) -> Unit) = content(null)
