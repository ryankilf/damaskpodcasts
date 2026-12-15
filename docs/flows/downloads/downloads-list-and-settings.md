# The Downloads list and Download settings

The Downloads list (Settings › Downloads, or the storage-full banner's Manage) is for managing
storage: a card measuring auto download's allowance, then what's in progress, what's downloaded
and the temporary copies. Download settings, behind its tune button, holds this device's rules.
Behaviour: [spec › The Downloads list](../../spec.md#the-downloads-list) and
[› Download settings](../../spec.md#download-settings).

## Getting there

- Settings' Downloads row and the banner's Manage both call
  [`ShellActions.onManageDownloads`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/App.kt),
  the one way to
  [`Destination.Downloads`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/navigation/Navigation.kt).
- [`SinglePane`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/Panes.kt)
  draws
  [`DownloadsScreen`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/DownloadsScreen.kt)
  for it, and
  [`DownloadSettingsScreen`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/DownloadSettingsScreen.kt)
  for [`Destination.DownloadSettings`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/navigation/Navigation.kt).
- Download settings opens from the heading's tune button, which
  [`topLevelAction`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/Chrome.kt)
  gives the Downloads list (the same
  [`TuneButton`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/IconButtons.kt)
  that opens Manage genres), and from the storage card's Change limit.

## The Downloads list

- [`DownloadsViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsViewModel.kt)
  combines the rotation and
  [`Downloads.view`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt)
  (which already leaves out a delete waiting on Undo; see [Delete and undo](delete-and-undo.md)) into
  [`DownloadsUiState`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsViewModel.kt).
- [`DownloadsView.storage`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt) sorts what's stored and sums it by origin, in raw numbers
  ([`StorageUse`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt)); the ViewModel only words it.
- Its rows are ordinary episode rows
  ([`toRow`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/episodes/EpisodeRows.kt)):
  In progress by when they were asked for, Downloaded newest first with its file size in place of
  the length, and Temporary copies (whole in the streaming cache and not already downloaded) with
  theirs.
- The storage card's figures are
  [`StorageUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsViewModel.kt):
  auto downloads against `DownloadPolicy.autoLimitBytes`, plus what you chose, the temporary
  copies and what's free. Sizes are worded by
  [`Sizes.bytes`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/format/Sizes.kt).
- [`DownloadsContent`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/DownloadsScreen.kt)
  draws it: the
  [`StorageCard`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/DownloadsScreen.kt),
  then each section with
  [`EpisodeRow`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/EpisodeRow.kt)
  and an end button instead of Play. Tapping a row opens the episode.
- The rows' buttons: cancel and delete are in [Delete and Undo](delete-and-undo.md). Keep, on a
  temporary copy
  ([`KeepButton`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/Buttons.kt)),
  calls
  [`DownloadsViewModel.onKeep`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsViewModel.kt),
  the same
  [`EpisodeDownloads.onKeep`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/EpisodeDownloads.kt)
  as the episode's button.

## Keep

- [`Downloads.keep`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt)
  makes an existing auto download yours
  ([`DownloadRepository.keep`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/DownloadRepository.kt)).
- For a temporary copy, it copies the audio out of the streaming cache with no network
  ([`StreamingCache.copyTo`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadPlatform.kt);
  Android's is
  [`CachedAudio`](../../../androidApp/src/main/kotlin/uk/co/kilfeder/damask/podcasts/downloads/CachedAudio.kt))
  into the download's file, and records it as done
  ([`DownloadRepository.markDone`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/DownloadRepository.kt)).
- Either way it runs between sweeps
  ([`DownloadSweep.between`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSweep.kt)):
  a sweep in the middle could delete the copied file as a stray before its record exists, or
  drop an auto download it had read just before Keep made it yours.
  If the cache has cleared it meanwhile, it's queued as a download instead.

## Download settings

- [`DownloadSettingsViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSettingsViewModel.kt)
  reads
  [`Downloads.settings`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt)
  into
  [`DownloadSettingsUiState`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSettingsViewModel.kt),
  with the pickers' choices beside it
  (`AUTO_COUNT_CHOICES`, `AUTO_LIMIT_CHOICES`, `AFTER_PLAYED_CHOICES`, `UNPLAYED_CHOICES`) and the
  defaults from
  [`DownloadPolicy`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadModel.kt).
  A number of days is worded the way people say it by
  [`Period.of`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/format/Period.kt).
- The screen uses Settings' own rows,
  [`SwitchRow`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/SettingRows.kt)
  and [`LinkRow`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/SettingRows.kt),
  and a radio-button
  [`ChoiceDialog`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/ChoiceDialog.kt)
  for each picker. Auto download's own rows show only while it's on.
- Every change goes through
  [`DownloadSettingsIntents`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSettingsViewModel.kt)
  to [`Downloads.setSettings`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt),
  which saves it
  ([`UserPreferencesRepository.setDownloads`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/UserPreferencesRepository.kt),
  one `app_setting` key per value by
  [`DownloadSettingsKeys`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSettings.kt))
  and sweeps at once ([Auto download and the sweep](auto-download-and-sweep.md)). The queue
  reconsiders too, as it watches the settings.
- "Hide episodes that can't play" is the one setting outside the rules' policy:
  [`DownloadSettings.hideUnplayable`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSettings.kt)
  ([Offline and space](offline-and-space.md)).

## Where rules live

- Defaults and the pickers' choices: [`DownloadPolicy`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadModel.kt).
- How settings are stored: [`DownloadSettingsKeys`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSettings.kt).
- The list's sections and the storage card's sums: [`DownloadsView.storage`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt); their words: [`DownloadsViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsViewModel.kt).
- Keep: [`Downloads.keep`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt).
