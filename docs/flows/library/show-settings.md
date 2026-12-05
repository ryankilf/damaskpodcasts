# Show settings

What you can change about one show from its page besides its genre: the order its episodes are
listed and played in, and copying its feed URL. How many episodes a show keeps follows from its
order, and reaching the end of its page loads the rest; it has no setting of its own on screen. The behaviour is in
[spec › Screens](../../spec.md#screens) (Show) and
[spec › Core concepts](../../spec.md#core-concepts) (Retention and show type). For the genre chip
see [genres](genres.md); for Unsubscribe see [unsubscribe and undo](unsubscribe-and-undo.md).

## The show's order

- The episode list's heading has the order chip,
  [`OrderedHeading`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/OrderedHeading.kt)
  on [`OrderChip`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/OrderChip.kt),
  the same one a genre's queue uses. A show offers newest and oldest first.
- A choice calls
  [`ShowViewModel.onOrderChange`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowViewModel.kt),
  which maps the UI's [`ListOrder`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/episodes/ListOrder.kt)
  to core's with
  [`toEpisodeOrder`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/episodes/ListOrder.kt)
  and calls
  [`AppGraph.setShowOrder`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/Orders.kt).
- [`ShowRepository.setEpisodeOrder`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/ShowRepository.kt)
  stores it as a synced write.
- For oldest first, `loadWholeIfOldestFirst` then loads the show whole straight away
  ([`AppGraph.loadWholeShows`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppGraph.kt)),
  to bring the older episodes back; see [refresh feeds](refresh-feeds.md).
- The order the show uses is
  [`Show.episodeOrder`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt):
  your choice, else oldest first for serials and newest first otherwise. The page lists
  [`Rotation.showOrder`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt),
  the big button plays
  [`nextUpIn`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Orderings.kt)
  of it, and the same order picks the show's candidate in its genre's queue and Up Next.

## How many episodes a show keeps

- [`Show.queueReach`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt)
  decides: serials, and shows listed oldest first by the show or by its genre, keep every episode;
  others keep the newest
  [`Show.QUEUE_REACH`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt),
  which is also as far back as the queues reach into them.
- Reaching the end of the page loads the rest when the feed has more
  ([`Show.hasMore`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt)):
  the list's last item is
  [`loadMore`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/Common.kt),
  as at the end of Up Next, which calls
  [`ShowViewModel.onLoadOlder`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowViewModel.kt)
  and shows a spinner while the whole show loads. From then on the show keeps everything
  ([`Show.wholeFeed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt)).
- It's applied when the feed is next stored, by
  [`Retention.episodesToPrune`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/retention/Retention.kt).

## Copy feed URL

- The page's menu,
  [`ShowMenu`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/ShowScreen.kt),
  copies [`ShowPageUi.feedUrl`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowPage.kt)
  to the clipboard and confirms with a message. Nothing is written. The URL is shown only when
  asked for, because a private feed's URL is its password.

## Where rules live

- A show's default order: [`Show.episodeOrder`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt).
- Order to comparator: [`EpisodeOrder.comparator`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt).
- What is kept: [`Show.queueReach`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt) and [`Retention`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/retention/Retention.kt).
- Writing the order and loading the show whole: [`AppGraph.setShowOrder`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/Orders.kt).
