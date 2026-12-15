# Up Next

How Home's Up Next is built: one episode from each genre in turn, genres least recently played
first, repeated to fill. Nothing about it is stored; it's worked out afresh from each snapshot, so
listening reorders it with no state to update. The behaviour is in
[spec › Ordering rules](../../spec.md#ordering-rules) and [rotation](../../rotation.md).

## Steps

- Any write to the tables the library reads makes
  [`AppGraph.library`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppGraph.kt)
  ([`LibraryRepository.observe`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/LibraryRepository.kt), which watches them)
  reload [`LibraryRepository.load`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/LibraryRepository.kt),
  and [`AppGraph.rotation`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppGraph.kt)
  builds a new [`Rotation`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt)
  over it, off the main thread.
- [`HomeViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/home/HomeViewModel.kt)
  asks for [`Rotation.upNext`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt).
- Genres are ordered by
  [`Rotation.genres`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt):
  [`leastRecentlyListened`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Orderings.kt)
  over [`ListenHistory.lastListened`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/ListenHistory.kt),
  never-listened first, then by name.
- Each genre offers its queue without the in-progress part: `genreRest` in
  [`Rotation`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt),
  in the genre's own order (see [a genre's queue](genre-queue.md)). A show's candidates are its
  unplayed episodes that aren't in progress, in the show's order.
- [`roundRobin`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/RoundRobin.kt)
  takes one from each genre per round, lazily, and stops when a full round adds nothing.
- Only subscribed shows take part, grouped by
  [`Library.showsByCategory`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Library.kt);
  a show whose genre is gone counts as Uncategorised.
- Offline with "hide what can't play" on, the ViewModel drops episodes
  [`DownloadsView.hidden`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadsView.kt)
  says to hide.
- It then takes a page with
  [`page`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/Flows.kt),
  which reads one past the page to know whether there's more. The size comes from
  [`QueuePaging`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/QueuePaging.kt),
  starting at [`PAGE_SIZE`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/Flows.kt).
- Rows are [`EpisodeRowUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/episodes/EpisodeRows.kt)
  from [`toRow`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/episodes/EpisodeRows.kt),
  drawn by [`HomeScreen`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/HomeScreen.kt)
  under In Progress (see [In Progress](in-progress.md)).
- Scrolling the end of the list into view composes
  [`loadMore`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/Common.kt),
  which calls (by itself, and again after each page while the end is still on screen, or from its Show more button) [`QueuePaging.onLoadMore`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/QueuePaging.kt)
  to grow the page by another [`PAGE_SIZE`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/Flows.kt).
- Swiping a row away calls
  [`QueuePaging.onMarkPlayed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/QueuePaging.kt),
  which marks it played on the app's scope
  ([`AppGraph.markPlayed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/episodes/EpisodeActions.kt));
  the new snapshot leaves it out.
- Playing from Up Next carries the Up Next context
  ([`PlaySource.UpNext`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/playback/PlaySource.kt)),
  so when it finishes [`Autoplay.next`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/playback/Autoplay.kt)
  takes the first item of a freshly built Up Next, with the genre just heard moved back.
- The same list also feeds the car
  ([`CarLibrary`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/car/CarLibrary.kt))
  and auto download
  ([`DownloadSweep`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/downloads/DownloadSweep.kt)).

## Where rules live

- The list itself: [`Rotation.upNext`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt).
- Least recently played first: [`leastRecentlyListened`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Orderings.kt) and [`ListenHistory`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/ListenHistory.kt).
- What counts as listened, and in progress: [`ListeningRules`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rules/ListeningRules.kt).
- Round-robin: [`roundRobin`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/RoundRobin.kt).
- Page size: [`PAGE_SIZE`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/Flows.kt).
