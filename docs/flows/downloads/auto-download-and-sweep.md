# Auto download and the sweep

A sweep is the background pass that keeps downloads tidy: it puts broken downloads back in the
queue, applies auto delete, asks for what auto download wants and drops what it doesn't, and
deletes files nothing points to. Behaviour:
[spec › Downloading](../../spec.md#downloading) (Auto download),
[› Deleting](../../spec.md#deleting) and
[› Polite background work](../../spec.md#polite-background-work).

## When it runs

- [`AppGraph`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppGraph.kt)
  starts downloads once per process:
  [`Downloads.start`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt)
  starts the queue and
  [`DownloadSweep.start`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSweep.kt).
- `DownloadSweep.start` sweeps at once and then every `EVERY_MS`, and again `SETTLE_MS` after the
  library or the network stops changing (a feed refresh writes in bursts).
- Changing a download setting sweeps too:
  [`Downloads.setSettings`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt)
  saves and then calls
  [`DownloadSweep.sweep`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSweep.kt).
  So switching auto download off cancels what it hadn't fetched straight away.
- A mutex keeps sweeps one at a time.

## One sweep

- [`DownloadSweep.requeueBroken`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSweep.kt):
  a download that says it's done but whose file is gone or empty
  ([`DownloadFiles.sizeOf`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadFiles.kt))
  goes back in the queue, as it was asked for.
- It reads the download rows **before** the library
  ([`freshRotation`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppGraph.kt)),
  so a download asked for in between never looks like one whose episode has gone (see
  [decisions](../../decisions.md)).
- Auto delete and the clean-ups:
  [`DownloadRules.toDelete`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt)
  decides what goes: any download whose episode or show has gone; auto downloads of shows you've
  left, or of In Progress episodes that have expired
  ([`ListeningRules.hasExpiredInProgress`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rules/ListeningRules.kt));
  and finished downloads past "After playing" or "If never played"
  ([`DownloadPolicy`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadModel.kt)).
  "After playing" counts from the later of finishing and downloading.
- Auto download:
  [`DownloadRules.autoPlan`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt)
  takes Up Next (`Rotation.upNext`, as far as `UP_NEXT_LOOKAHEAD`), the rows that survived auto
  delete, the library and the policy, and returns an
  [`AutoPlan`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadModel.kt):
  what to fetch and what to drop. It decides the count and size limits, episodic shows' older
  episodes giving way, and which auto download makes room. Downloads you chose are never in it.
  Switched off, it drops only what it hasn't fetched yet.
- Everything to delete or drop goes through
  [`Downloads.remove`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/Downloads.kt):
  the rows first, then the files and any part files.
- What to fetch is queued as auto downloads with
  [`DownloadRepository.request`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/DownloadRepository.kt);
  the queue runs them after yours, and only where
  [`DownloadRules.hold`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt)
  allows auto downloads (Wi-Fi, unless "Also on mobile data" is on and Data Saver is off). See
  [Download an episode](download-an-episode.md) for the rest.
- Orphans:
  [`DownloadSweep.clearStrays`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSweep.kt)
  keeps every row's file and part file (done or not, since a finishing download has its file
  before its row says so) and deletes whatever else
  [`DownloadFiles.strays`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadFiles.kt)
  finds in the folder: leftovers from crashes, killed downloads and deleted rows.

## Elsewhere

- Feed retention never prunes an episode you chose to download, but does prune ones auto download
  fetched
  ([`Retention`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/retention/Retention.kt));
  the next sweep then deletes the file, as its episode has gone.
- Unsubscribing removes a show's auto downloads the same way: the sweep that follows the library
  change sees the show is no longer subscribed.

## Where rules live

- Auto download: [`DownloadRules.autoPlan`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt), alone (the sweep has no copy of its look into Up Next).
- Auto delete and the other clean-ups: [`DownloadRules.toDelete`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt).
- Settings and their defaults and choices: [`DownloadPolicy`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadModel.kt).
- When sweeps run, and stray files: [`DownloadSweep`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSweep.kt).
