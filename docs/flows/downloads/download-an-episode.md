# Download an episode

Tapping the download button on an episode's screen asks for that one episode, and the shared
queue fetches it in the background, one at a time, while the row and the button show how far it's
got. Behaviour: [spec › Downloading](../../spec.md#downloading) and
[› Row states](../../spec.md#row-states).

## Asking

- The button sits level with the show's name on the episode's screen (which is Now Playing), with
  its state on the line under it:
  [`NowPlayingScreen`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/NowPlayingScreen.kt)
  draws [`DownloadButton`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadButton.kt)
  and [`downloadMeta`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadStatus.kt).
  What the button shows and says follows the episode's
  [`DownloadKind`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadUi.kt).
- The episode's ViewModel hands the button's taps to
  [`EpisodeDownloads`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/EpisodeDownloads.kt)
  (through [`EpisodeViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/episodes/EpisodeViewModel.kt)),
  the one set of download actions every screen uses.
- [`EpisodeDownloads.onDownloadButton`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/EpisodeDownloads.kt)
  reads the episode's state and picks what the tap means: download or retry, cancel, go ahead on
  mobile data (the hourglass while waiting for Wi-Fi), or Keep a temporary copy (see
  [Delete and Undo](delete-and-undo.md) for the tick's menu, and [Mobile data](mobile-data.md) for
  the hourglass).
- To download, it estimates the size with
  [`DownloadRules.estimateBytes`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt)
  and passes the episode to
  [`DownloadRequests.ask`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt).
- `ask` checks [`DownloadRules.asksAboutMobile`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt):
  on mobile data it holds the request and the shell asks first ([Mobile data](mobile-data.md));
  otherwise it goes straight to
  [`Downloads.request`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt).
- `Downloads.request` writes a queued row, as one you chose, through
  [`DownloadRepository.request`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/DownloadRepository.kt).
  Its SQL, [`request`](../../../shared/core/src/commonMain/sqldelight/uk/co/kilfeder/damask/podcasts/core/db/Download.sq),
  is an upsert: an auto download becomes yours, and a failed one goes back in the queue.

## Running

- [`Downloads.records`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt)
  watches the `download` table
  ([`DownloadRepository.observeAll`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/DownloadRepository.kt)), so the new row reaches the queue with no further call.
- [`DownloadQueue.reconsider`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadQueue.kt)
  runs on every change to the rows, the network or the settings. It runs whatever
  [`DownloadRules.next`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt) picks: the running download if it's still allowed,
  and otherwise the first queued one that
  [`DownloadRules.hold`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt)
  lets through: yours before auto downloads, oldest request first. A download the network no
  longer allows is cancelled, and resumes later from its part file.
- [`DownloadQueue.run`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadQueue.kt)
  first checks free space against [`DownloadRules.RESERVE_BYTES`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt) ([Offline and space](offline-and-space.md)),
  then looks up the audio address with
  [`EpisodeRepository.media`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/EpisodeRepository.kt).
  With no address left, the download fails.
- [`DownloadFiles.fileFor`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadFiles.kt)
  names the file from the episode's key (keeping the address's extension), and
  [`DownloadFiles.partFor`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadFiles.kt)
  names the part file it's written into.
- [`AudioTransfer.fetch`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/AudioTransfer.kt)
  carries on from whatever the part file already holds, with an HTTP range request, through
  [`AudioFetch.open`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/AudioFetch.kt),
  the same client and rules as streaming. A server that ignores the range sends it all again, and
  the file starts again too.
- Anything but audio is a
  [`TransferFailed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/AudioFetch.kt):
  an error status, a redirect left unfollowed, an empty answer or one that closed early.
- When the transfer ends,
  [`DownloadFiles.finish`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadFiles.kt)
  moves the part file into place and
  [`DownloadRepository.markDone`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/DownloadRepository.kt)
  records the path, size and time.
- A failure while online is marked with
  [`DownloadRepository.markFailed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/DownloadRepository.kt);
  one while offline isn't a failure, and the queue tries again when the network's back
  ([`DownloadRules.failsOn`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt)).
- From then on, playback reads the downloaded file first:
  [`selectMedia`](../../../shared/core/src/commonMain/sqldelight/uk/co/kilfeder/damask/podcasts/core/db/Feed.sq)
  joins finished downloads, and
  [`PlaybackPlan.of`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/playback/PlaybackPlan.kt)
  plays the local path when there is one.

## Showing progress

- The transfer reports bytes as it goes; `DownloadQueue.progressFor` passes them on at most every
  `PROGRESS_EVERY_MS`, into memory only (`DownloadQueue.progress`). Progress is never written, so
  the library doesn't reload on every chunk.
- [`Downloads.view`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt)
  combines the rows, the progress, the running download, the network, the settings and the
  temporary copies into one
  [`DownloadsView`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt).
- [`DownloadsView.status`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt)
  turns that into one episode's
  [`DownloadUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadUi.kt):
  its kind, its size (the file's, else the estimate) and its progress. A queued download that's
  held says why, from `DownloadRules.hold`.
- Every row gets it through
  [`toRow`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/episodes/EpisodeRows.kt),
  and draws it as
  [`DownloadMark`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadStatus.kt)
  after the length: a filling
  [`ProgressRing`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadStatus.kt)
  while downloading, otherwise the kind's icon
  ([`icon`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadStatus.kt)),
  the same icon the button and Download episodes use.

## Where rules live

- What may download on which network: [`DownloadRules.hold`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt).
- Size estimates: [`DownloadRules.estimateBytes`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt).
- Queue order, the space kept free, and what counts as failed: [`DownloadRules.next`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt), [`DownloadRules.RESERVE_BYTES`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt) and [`DownloadRules.failsOn`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt); running them one at a time, and pausing: [`DownloadQueue`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadQueue.kt).
- Resuming, and what counts as a finished download: [`AudioTransfer`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/AudioTransfer.kt) and [`AudioFetch`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/AudioFetch.kt).
- File names: [`DownloadFiles`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadFiles.kt).
- An episode's state on screen: [`DownloadsView.status`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt), and its icon: [`icon`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadStatus.kt).
