# Delete a download, and Undo

Deleting one download, from the episode's button or from the Downloads list, hides it at once
and offers Undo; the file goes only once Undo's chance has passed. Cancelling one on its way and
Delete all and clearing auto downloads act straight away, once confirmed. Behaviour: [spec › Downloading](../../spec.md#downloading) (the
button's menu) and [› The Downloads list](../../spec.md#the-downloads-list).

## Deleting one, with Undo

- On the episode's screen, the downloaded tick opens a menu
  ([`DownloadButton`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/DownloadButton.kt),
  through [`AnchoredMenu`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/MenuScope.kt))
  with Delete download, so it's never one tap.
- In the Downloads list's Downloaded section, each row's bin calls
  [`DownloadsViewModel.onDelete`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsViewModel.kt).
- Both end in
  [`EpisodeDownloads.onRemoveDownload`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/EpisodeDownloads.kt),
  which calls
  [`DownloadRequests.deleteWithUndo`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt).
- `deleteWithUndo` adds the keys to
  [`Downloads.deleting`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt),
  which [`Downloads.view`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt) leaves out, so every screen (the
  Downloads list, the episode's button, row marks) shows it as not downloaded at once, and emits
  [`DownloadEvent.Deleted`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt).
  The file stays on disk meanwhile.
- [`AppViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt)
  turns the event into
  [`AppMessage.DownloadsDeleted`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt),
  and the shell's
  [`ShowMessages`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/AppMessages.kt)
  shows the snackbar with Undo.
- The snackbar's outcome decides, with no timer of its own, so Undo works for exactly as long as
  it's on screen, however long that is and however late it appears behind other messages.
- Undo goes through
  [`AppViewModel.onMessageClosed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt)
  to [`DownloadRequests.undoDelete`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt),
  which takes the keys out of `deleting`, so the download is back as it was.
- Any other ending (timed out, swiped away, or the shell gone before it finished) goes through
  [`AppViewModel.onMessageClosed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt)
  to [`DownloadRequests.finishDelete`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt),
  which removes whatever is still in `deleting` with
  [`Downloads.remove`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt):
  the rows through
  [`DownloadRepository.delete`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/DownloadRepository.kt),
  then each file and any part file with
  [`DownloadFiles.delete`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadFiles.kt).

## Cancelling, with nothing to undo

- The button while downloading, queued or waiting for space, and the cross on a row in the
  Downloads list's In progress
  ([`DownloadsViewModel.onCancel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsViewModel.kt)),
  both reach
  [`EpisodeDownloads.onCancel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/EpisodeDownloads.kt)'s
  `cancelNow`: `Downloads.remove` at once, as nothing was saved yet.
- With its row gone,
  [`DownloadQueue.reconsider`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadQueue.kt)
  cancels the transfer, and
  [`DownloadQueue.run`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadQueue.kt)
  deletes the part file (a download paused rather than cancelled keeps it, to resume).

## Delete all, and clearing auto downloads

- **Delete all**, beside the Downloaded heading, asks first
  ([`ClearDialog`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/DownloadsScreen.kt), from
  [`ClearUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsViewModel.kt)), then
  [`DownloadsViewModel.onDeleteAll`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsViewModel.kt) calls
  [`Downloads.removeAll`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt): every download, done or on its way, with no Undo (the
  dialog is the safeguard; its size and count are the finished downloads, which is what it
  frees). Auto download is left as it is. Listening positions are untouched.
- **The storage card's clear**, offered once auto download has finished something, asks with the
  same dialog, then [`DownloadsViewModel.onClearAuto`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsViewModel.kt) calls
  [`Downloads.stopAuto`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt). It switches auto download off first, through
  [`Downloads.setSettings`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt), whose sweep drops what it hadn't fetched; otherwise
  the next sweep would fetch the same episodes again. Then it removes every auto download. Ones
  you chose stay. While auto download is on, the button and the dialog say it turns it off
  (`ClearUi.turnsOffAuto`, worked out once in the ViewModel).
- Temporary copies' own Clear all is
  [`DownloadsViewModel.onClearTemporary`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsViewModel.kt),
  which clears them from the streaming cache through
  [`Downloads.clearTemporary`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt)
  and [`StreamingCache.remove`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadPlatform.kt).

## Where rules live

- One episode's delete and cancel, the same on every screen: [`EpisodeDownloads`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/EpisodeDownloads.kt).
- Undo's window and the hidden-until-gone set: [`DownloadRequests`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadRequests.kt).
- Removing rows and files together: [`Downloads.remove`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt).
- Deletes no one asked for (auto delete, orphans): [Auto download and the sweep](auto-download-and-sweep.md).
