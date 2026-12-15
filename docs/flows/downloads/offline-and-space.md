# Offline, free space and keeping downloads alive

What each platform tells the shared downloads code (the network, the folder and its free space)
and what follows from it: offline lists dim or hide what can't play and show a banner, downloads
pause when space runs low, and on Android a foreground service keeps the process alive while
downloads are pending. Behaviour: [spec › Offline](../../spec.md#offline),
[› Downloading](../../spec.md#downloading) (Networks, Storage full) and
[› Polite background work](../../spec.md#polite-background-work).

## What the platform supplies

- [`DownloadPlatform`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadPlatform.kt)
  is the interface: the network as a
  [`NetworkStatus`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadPlatform.kt),
  the folder, `freeBytes`, the streaming cache, and `onPendingChanged`.
- Android:
  [`AndroidDownloads`](../../../androidApp/src/main/kotlin/uk/co/kilfeder/damask/podcasts/downloads/AndroidDownloads.kt),
  with the network from
  [`NetworkMonitor`](../../../androidApp/src/main/kotlin/uk/co/kilfeder/damask/podcasts/downloads/NetworkMonitor.kt)
  (unmetered counts as Wi-Fi, then roaming, then mobile data, and Data Saver read each time) and
  temporary copies from
  [`CachedAudio`](../../../androidApp/src/main/kotlin/uk/co/kilfeder/damask/podcasts/downloads/CachedAudio.kt).
- Desktop:
  [`DesktopDownloads`](../../../shared/presentation/src/jvmMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/DesktopDownloads.kt),
  with no temporary copies, on the network
  [`DesktopNetwork`](../../../shared/presentation/src/jvmMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/DesktopNetwork.kt)
  sees: it looks at the computer's network interfaces every `POLL_MS` (the JVM can't be told
  when they change), offline when none is up, and never metered.
- iOS for now:
  [`NoDownloads`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadPlatform.kt):
  not available, so no buttons and nothing ever dimmed.
- [`Downloads.connection`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt)
  maps the platform's network to core's
  [`Connection`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadModel.kt),
  which the rules and
  [`DownloadsView`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt)
  read. A change of network reconsiders the queue and, once it settles, sweeps.

## Offline

- [`DownloadsView.offline`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt)
  is true where downloads are available and there's no network.
- What can play:
  [`DownloadsView.playable`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt),
  anything while online, else only a kind that's
  [`DownloadKind.local`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadUi.kt)
  (a download or a temporary copy).
- Dimmed:
  [`toRow`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/episodes/EpisodeRows.kt)
  sets `EpisodeRowUi.unplayable`, and
  [`EpisodeRow`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/EpisodeRow.kt)
  draws the row at `Alphas.Disabled`, says why to screen readers, and turns its play button off.
- Hidden instead, with "Hide episodes that can't play" on:
  [`DownloadsView.hidden`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt),
  filtered out by
  [`HomeViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/home/HomeViewModel.kt),
  [`GenreQueueViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenreQueueViewModel.kt)
  and [`ShowViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowViewModel.kt).
- Autoplay skips what can't play:
  [`PlaybackCore.moveOn`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/playback/PlaybackCore.kt),
  which picks what follows an episode that ended, was marked played or was skipped with the
  car's Next, passes `DownloadsView.playable` to
  [`Autoplay.next`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/playback/Autoplay.kt).
- Downloads offline:
  [`DownloadRules.hold`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt)
  holds every one, and a transfer that fails while offline isn't marked failed
  ([`DownloadRules.failsOn`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt), asked by
  [`DownloadQueue`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadQueue.kt)'s
  `failed`), so it carries on when the network's back.

## The banner

- [`banner`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadUi.kt)
  picks the one
  [`DownloadBanner`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadUi.kt):
  offline outranks storage full.
- [`DownloadSelection.rows`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt)
  puts it in each list's
  [`DownloadListUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSelection.kt),
  and [`DownloadSelectionFrame`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadSelectionFrame.kt)
  draws it above the list (not in it) as
  [`DownloadBannerBar`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadNotices.kt),
  with Manage for storage full ([The Downloads list](downloads-list-and-settings.md)).

## Free space

- Android and desktop measure it the same way,
  [`freeBytesAt`](../../../shared/presentation/src/jvmAndAndroidMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/FreeSpace.kt)
  (the folder's disk, or its parent's before the folder exists), as their
  [`DownloadPlatform.freeBytes`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadPlatform.kt).
- [`DownloadQueue.run`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadQueue.kt)
  won't start below [`DownloadRules.RESERVE_BYTES`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt), and `DownloadQueue.progressFor` checks again every
  `SPACE_CHECK_BYTES`, stopping the transfer (its part file kept) when it runs low.
- `DownloadQueue.waitForSpace` sets `spaceFull` and looks again after `SPACE_RETRY_MS`. Meanwhile
  [`DownloadsView.status`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt)
  shows queued downloads as waiting for space, and the banner says storage is full. Nothing is
  ever deleted for space.
- Download episodes shows the same free space against what you've ticked
  ([Download episodes](download-episodes-selection.md)), and the Downloads list's card says it too.

## Keeping downloads alive on Android

- [`Downloads.start`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt)
  tells the platform whenever downloads start or stop waiting to run, through
  [`DownloadPlatform.onPendingChanged`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadPlatform.kt).
- [`AndroidDownloads.onPendingChanged`](../../../androidApp/src/main/kotlin/uk/co/kilfeder/damask/podcasts/downloads/AndroidDownloads.kt)
  starts or stops
  [`DownloadService`](../../../androidApp/src/main/kotlin/uk/co/kilfeder/damask/podcasts/downloads/DownloadService.kt),
  a data sync foreground service with a quiet notification. It does no work itself: the shared
  queue runs as long as the process does.
- If Android won't start it from the background,
  [`DownloadService.start`](../../../androidApp/src/main/kotlin/uk/co/kilfeder/damask/podcasts/downloads/DownloadService.kt)
  lets it go, and downloads carry on while the process lives. When Android's daily limit for data
  sync runs out,
  [`DownloadService.onTimeout`](../../../androidApp/src/main/kotlin/uk/co/kilfeder/damask/podcasts/downloads/DownloadService.kt)
  stops the service, and the queue resumes from part files next time.

## Where rules live

- What plays offline: [`DownloadsView.playable`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt), and what's hidden: [`DownloadsView.hidden`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt).
- Which banner: [`banner`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadUi.kt).
- Which network kind is which: each platform's monitor, such as [`NetworkMonitor`](../../../androidApp/src/main/kotlin/uk/co/kilfeder/damask/podcasts/downloads/NetworkMonitor.kt); what each kind allows: [`DownloadRules.hold`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt).
- Free space: [`freeBytesAt`](../../../shared/presentation/src/jvmAndAndroidMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/FreeSpace.kt), and when to pause: [`DownloadRules.RESERVE_BYTES`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt), applied by [`DownloadQueue`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadQueue.kt).
