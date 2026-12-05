package uk.co.kilfeder.damask.podcasts.ui.components

import uk.co.kilfeder.damask.podcasts.presentation.app.AppIntents
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSelecting
import uk.co.kilfeder.damask.podcasts.presentation.downloads.DownloadSettingsIntents
import uk.co.kilfeder.damask.podcasts.presentation.downloads.MobileDataAnswers
import uk.co.kilfeder.damask.podcasts.presentation.genres.GenreEdits

/*
 * A ViewModel's intents on their own, to hand down: only a screen's top composable holds its
 * ViewModel. Kotlin can't delegate to a type parameter, so each interface needs its own line;
 * they all live here, so there's one way to do it. Add new ones here.
 */

internal fun downloadSelecting(viewModel: DownloadSelecting): DownloadSelecting =
    object : DownloadSelecting by viewModel {}

internal fun downloadSettings(viewModel: DownloadSettingsIntents): DownloadSettingsIntents =
    object : DownloadSettingsIntents by viewModel {}

internal fun mobileDataAnswers(viewModel: MobileDataAnswers): MobileDataAnswers =
    object : MobileDataAnswers by viewModel {}

internal fun genreEdits(viewModel: GenreEdits): GenreEdits = object : GenreEdits by viewModel {}

internal fun appIntents(viewModel: AppIntents): AppIntents = object : AppIntents by viewModel {}
