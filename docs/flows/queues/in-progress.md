# In Progress

Home's In Progress: episodes you've started and not finished, the one you were just listening to
first. An episode leaves it when you finish it, mark it played, or leave it untouched long
enough to expire. Expiry is worked out when the list is read; nothing is ever written for it. The
behaviour is in [spec › Screens](../../spec.md#screens) (Home: In Progress) and
[rotation › Listening](../../rotation.md#listening).

## Steps

- [`HomeViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/home/HomeViewModel.kt)
  asks the current [`Rotation`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt)
  for [`Rotation.inProgress`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt),
  over every subscribed show.
- Each episode is tested by
  [`ListeningRules.isInProgress`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rules/ListeningRules.kt):
  it has a position, and either isn't played or was played back since being marked played, and
  it was touched within the expiry window.
- The list is sorted by
  [`recentlyPlayedFirst`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Orderings.kt),
  the position's HLC. It isn't paged.
- [`InProgressPanel`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/InProgress.kt)
  shows the first [`IN_PROGRESS_PREVIEW`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/InProgress.kt)
  on Home, with See all opening
  [`InProgressScreen`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/InProgress.kt),
  which reads the same Home state. A genre's page uses the same panel for its own in-progress
  episodes (see [a genre's queue](genre-queue.md)).
- Each row is a [`ResumeRow`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/InProgress.kt),
  which plays with [`PlaySource.Resume`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/playback/PlaySource.kt):
  no new context, so the episode carries on in the one it was started from.
- In-progress episodes are kept out of Up Next and out of the rest of a genre's queue, since
  each show's candidates skip them (`candidates` in
  [`Rotation`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt)).

## Expiry

- The window is
  [`ListeningSettings.inProgressExpiryMs`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rules/ListeningRules.kt),
  defaulting to
  [`DEFAULT_IN_PROGRESS_EXPIRY_MS`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rules/ListeningRules.kt)
  ([`HALF_YEAR_DAYS`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Time.kt)).
  It's measured from the position's last write; serial shows never expire.
- An expired episode drops out of In Progress at the next snapshot. Being unplayed and no longer
  in progress, it's an ordinary candidate again in its genre's queue and Up Next (if it's within
  its show's [`Show.queueReach`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt)),
  and its row shows no progress.
- It also loses its protection from pruning
  ([`Retention.episodesToPrune`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/retention/Retention.kt)),
  and an automatic download of it is deleted at the next sweep
  ([`ListeningRules.hasExpiredInProgress`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rules/ListeningRules.kt),
  used by [`DownloadRules.toDelete`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt)).
- Playing it again writes a new position, which brings it straight back.

## Where rules live

- What's in progress, and expiry: [`ListeningRules.isInProgress`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rules/ListeningRules.kt).
- The order: [`recentlyPlayedFirst`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Orderings.kt).
- The list: [`Rotation.inProgress`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt).
- How many Home shows before See all: [`IN_PROGRESS_PREVIEW`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/InProgress.kt).
