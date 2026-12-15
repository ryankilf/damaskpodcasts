# Mobile data

Before a download you asked for uses mobile data, the app asks once: download now, or wait for
Wi-Fi. Ticking "Don't ask again" turns the question off and offers Undo. The question and its
snackbar belong to the shell, whoever asked (the episode's button or Download episodes).
Behaviour: [spec › Downloading](../../spec.md#downloading) (Networks and Roaming).

## Asking

- [`DownloadRequests.ask`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt)
  is where every request starts ([Download an episode](download-an-episode.md),
  [Download episodes](download-episodes-selection.md)). It asks
  [`DownloadRules.asksAboutMobile`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt)
  whether this network and the settings call for the question. Roaming with downloads off never
  asks: the download just waits for Wi-Fi.
- If so, the keys and their estimated size are held as the pending request, and
  [`DownloadRequests.prompt`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt)
  publishes a
  [`MobileDataPromptUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt)
  (how many, and about how big).
- [`AppViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt)
  carries it as
  [`AppUiState.mobileDataPrompt`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt),
  and delegates the answers to `DownloadRequests` through
  [`MobileDataAnswers`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt).
- The shell ([`Shell`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/App.kt))
  shows [`MobileDataDialog`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadNotices.kt)
  while there's a prompt, with the "Don't ask again" box as a
  [`CheckRow`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/ChoiceRows.kt).

## Answering

- **Download now on mobile data:**
  [`DownloadRequests.onMobileDataDownloadNow`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt)
  queues them with `mobileOk` set, which
  [`DownloadRules.hold`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt)
  lets through on mobile data.
- **Wait for Wi-Fi, or dismissing the dialog:**
  [`DownloadRequests.onMobileDataWait`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt)
  queues them without it, so they show the hourglass, waiting for Wi-Fi.
- Tapping that hourglass later is asking to go ahead:
  [`EpisodeDownloads.onDownloadButton`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/EpisodeDownloads.kt)
  calls [`Downloads.allowMobile`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt),
  which sets the row's flag through
  [`DownloadRepository.allowMobile`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/DownloadRepository.kt).

## "We won't ask again", and Undo

- With the box ticked, `onMobileDataDownloadNow` also turns "Ask before using mobile data" off
  (`DownloadRequests.setAsk`, through
  [`Downloads.setSettings`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt))
  and emits
  [`DownloadEvent.StoppedAsking`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt).
- `AppViewModel` turns the event into
  [`AppMessage.StoppedAskingAboutMobileData`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt),
  which [`ShowMessages`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/AppMessages.kt)
  shows as a snackbar with Undo.
- Undo goes through
  [`AppViewModel.onMessageClosed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt)
  to [`DownloadRequests.undoStoppedAsking`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt):
  the setting goes back on, each of those downloads loses its go-ahead (`Downloads.allowMobile`),
  so the queue pauses them, and the same question is asked again with the box unticked.

## Where rules live

- When to ask: [`DownloadRules.asksAboutMobile`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt).
- What may run on mobile data or while roaming: [`DownloadRules.hold`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt).
- The question, its answers and the Undo: [`DownloadRequests`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt), one per process.
- Which network this is: the platform's `DownloadPlatform.network` ([Offline and space](offline-and-space.md)).
