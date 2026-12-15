package uk.co.kilfeder.damask.podcasts.ui.components

import androidx.compose.runtime.staticCompositionLocalOf

/** Shows a short message in the app's snackbar. The shell provides it; previews and tests get a no-op. */
internal val LocalShowMessage = staticCompositionLocalOf<(String) -> Unit> { {} }
