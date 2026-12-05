package uk.co.kilfeder.damask.podcasts.ui.platform

import kotlinx.coroutines.runBlocking

/**
 * [text] for Android's callbacks that must answer at once (Media3's browse tree and commands, a
 * notification). Strings are read from the app's own resources and cached, so it's quick.
 */
fun PlatformText.textNow(vararg args: Any): String = runBlocking { text(*args) }
