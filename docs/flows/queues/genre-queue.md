# A genre's queue

What a genre's page lists and plays: its in-progress episodes first, then the rest in the genre's
order, which you choose with the order chip. That order is also what Home's Up Next takes from the
genre and what autoplay plays next in it. The behaviour is in
[spec › Ordering rules](../../spec.md#ordering-rules) and [spec › Screens](../../spec.md#screens)
(Category queue).

## Steps

- Opening a genre from Genres (see [the Genres list](genres-list.md)) or from anywhere else goes
  through [`AppViewModel.onOpenGenre`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt)
  to [`GenreQueueScreen`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/GenreQueueScreen.kt)
  and its [`GenreQueueViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenreQueueViewModel.kt).
- The ViewModel asks the current
  [`Rotation`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt)
  for [`Rotation.genreQueue`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt).
- The queue starts with the genre's in-progress episodes from
  [`Rotation.inProgress`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt),
  limited to its shows and leaving out played episodes being heard again; see
  [In Progress](in-progress.md).
- The rest comes from the genre's
  [`Category.order`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt),
  a [`GenreOrder`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt).
  Variety is `showRounds`: shows least recently played first, one unplayed episode each per round
  through [`roundRobin`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/RoundRobin.kt),
  each show's episode chosen in its own order. Newest or oldest first
  ([`GenreOrder.byDate`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt))
  lists every unplayed episode in the genre by date.
- The ViewModel drops what offline can't play, takes a page with
  [`page`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/Flows.kt)
  at the size [`QueuePaging`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/QueuePaging.kt)
  holds, and splits the rows into the in-progress panel and Up next. Loading more and swiping to
  mark played work exactly as on [Up Next](up-next.md).
- The header shows the covers of the shows coming next,
  [`Rotation.coverShows`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt)
  through [`covers`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenresViewModel.kt),
  and when it was last played,
  [`lastPlayed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/format/LastPlayed.kt).
  The big button plays the first item, with the genre as its context
  ([`PlaySource.Genre`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/playback/PlaySource.kt)),
  so [`Autoplay.next`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/playback/Autoplay.kt)
  carries on down this queue.
- An empty genre offers Find more, which opens Discover searching for the genre's name: the
  query travels with the navigation
  ([`NavState.select`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/navigation/Navigation.kt),
  as a [`DiscoverQuery`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/navigation/Navigation.kt)),
  and [`DiscoverViewModel.onOpenedWith`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/DiscoverViewModel.kt) takes it once.

## Changing the order

- The Up next heading's chip is
  [`OrderedHeading`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/OrderedHeading.kt),
  offering variety, newest and oldest first.
- A choice calls
  [`GenreQueueViewModel.onOrderChange`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenreQueueViewModel.kt),
  which maps it with
  [`toGenreOrder`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/episodes/ListOrder.kt)
  and calls [`AppGraph.setGenreOrder`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/Orders.kt)
  with the genre's current shows.
- [`GenreRepository.setOrder`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/GenreRepository.kt)
  stores it as a synced write. For oldest first the genre's shows are then loaded whole straight
  away, to bring their older episodes back; see [refresh feeds](../library/refresh-feeds.md).
- From then on [`Show.queueReach`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt)
  keeps every episode of the genre's shows, and the queue reaches them all, since the genre lists
  them oldest first. Newest first and variety reach each show's newest
  [`Show.QUEUE_REACH`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt).
- The genre's menu on this page (colour, rename, delete) is covered in
  [genres](../library/genres.md).

## Where rules live

- The queue: [`Rotation.genreQueue`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt).
- The orders a genre can take: [`GenreOrder`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt) and [`GenreOrder.byDate`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt).
- Shows within a genre, least recently played first: [`leastRecentlyListened`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Orderings.kt).
- How far back into each show: [`Show.queueReach`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt).
- Writing the order and loading the shows whole: [`AppGraph.setGenreOrder`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/Orders.kt).
- The UI's order type, mirroring core's: [`ListOrder`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/episodes/ListOrder.kt).
