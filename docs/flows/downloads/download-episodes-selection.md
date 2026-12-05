# Download episodes

"Download episodes…" beside a list's heading turns the list into a selection: tick rows by hand,
or have it tick the next few episodes or hours, then download them in one go. It's on Up Next, a
genre's queue and a subscribed show's episodes, built the same way on all three. Behaviour:
[spec › Downloading](../../spec.md#downloading).

## Entering

- Each list's ViewModel owns a
  [`DownloadSelection`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt)
  and delegates
  [`DownloadSelecting`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt)
  to it: [`HomeViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/home/HomeViewModel.kt),
  [`GenreQueueViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenreQueueViewModel.kt)
  and [`ShowViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowViewModel.kt).
- The heading's button is
  [`headingButton`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadSelectionFrame.kt),
  which draws
  [`DownloadEpisodesButton`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadSelectionFrame.kt)
  only where this device can download, the screen offers it (a show once subscribed) and the list
  isn't already choosing.
- Tapping it calls
  [`DownloadSelection.onStartSelecting`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt),
  which starts counting episodes, from `DEFAULT_NEXT`.

## The rows and the sheet

- Each list builds its rows through
  [`DownloadSelection.rows`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt),
  which gives every row its
  [`RowSelection`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt)
  and the list one
  [`DownloadListUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt):
  the banner, whether it can download, and the sheet's
  [`DownloadSelectionUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt).
- The rows it's given are what's loaded in the list, so the count never fetches more; loading
  more raises the cap. Only episodes still to hear are counted (`Episode.isPlayed`), and only
  rows that aren't downloaded or on their way can be ticked (`TICKABLE`).
- While counting, the first so many episodes, or hours' worth of them, are ticked afresh
  (`DownloadSelection.firstOf`); the size is
  [`DownloadRules.estimateBytes`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt)
  summed, against
  [`DownloadsView.freeBytes`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt)
  (the phone's free space, not auto download's allowance).
- [`DownloadSelectionFrame`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadSelectionFrame.kt)
  wraps each list: the banner above it, and, while selecting, the sheet docked under it
  (`SelectionSheet`), which isn't modal. Back or the close button calls
  [`DownloadSelection.onStopSelecting`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt).
- In the row,
  [`EpisodeRow`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/EpisodeRow.kt)
  shows a checkbox, or the greyed downloaded mark, in place of its usual end; the play button
  keeps its meaning.

## Choosing

- "Episodes | Hours | I'll choose" is a
  [`SegmentedChoice`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/SegmentedChoice.kt)
  over [`PickBy`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt)
  (`PickByChooser`); the stepper is `NextStepper`. Both call
  [`DownloadSelection.onPickChange`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt):
  counting ticks afresh, by hand keeps the ticks.
- A row's tap while selecting ticks it instead of opening it
  ([`tapOr`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadSelectionFrame.kt)),
  through [`DownloadSelection.onToggleSelected`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt),
  which also switches to I'll choose, so the stepper never shows a number the ticks don't match.

## Downloading them

- "Download _n_ episodes" calls
  [`DownloadSelection.onDownloadSelected`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt),
  which passes the ticked episodes and their estimated size to
  [`DownloadRequests.ask`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt)
  and leaves the mode.
- From there it's the same as one episode: the [mobile-data question](mobile-data.md) if it
  applies, then the queue ([Download an episode](download-an-episode.md)).

## Where rules live

- What's counted, what can be ticked, and the sizes: [`DownloadSelection`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt), the one model for all three lists.
- The sheet and the heading button: [`DownloadSelectionFrame`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadSelectionFrame.kt).
- Size estimates: [`DownloadRules.estimateBytes`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt).
