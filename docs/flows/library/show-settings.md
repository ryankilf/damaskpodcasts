# Show settings

What you can change about one show from its page besides its genre: the order its episodes are
listed and played in, and copying its feed URL. Every show keeps every episode; how far back the
queues reach into it follows from its order. The behaviour is in
[spec › Screens](../../spec.md#screens) (Show) and
[spec › Core concepts](../../spec.md#core-concepts) (Every episode is kept, and show type). For the genre chip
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
  and writes it on the database thread.
- [`ShowRepository.setEpisodeOrder`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/ShowRepository.kt)
  stores it as a synced write. Nothing is fetched: every episode is already stored.
- The order the show uses is
  [`Show.episodeOrder`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt):
  your choice, else oldest first for serials and newest first otherwise. The page lists
  [`Rotation.showOrder`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt),
  the big button plays
  [`nextUpIn`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Orderings.kt)
  of it, and the same order picks the show's candidate in its genre's queue and Up Next.

## How far back the queues reach

- The page lists every episode. The queues take the show's candidates from as far back as
  [`Show.queueReach`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt)
  allows: serials, and shows listed oldest first by the show or by its genre, reach every episode;
  others reach their newest
  [`Show.QUEUE_REACH`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt),
  played or not. It's applied as
  [`Rotation`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt)
  picks each show's candidates.

## Copy feed URL

- The page's menu,
  [`ShowMenu`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/ShowScreen.kt),
  copies [`ShowPageUi.feedUrl`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowPage.kt)
  to the clipboard and confirms with a message. Nothing is written. The URL is shown only when
  asked for, because a private feed's URL is its password.

## Where rules live

- A show's default order: [`Show.episodeOrder`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt).
- Order to comparator: [`EpisodeOrder.comparator`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt).
- How far back the queues reach: [`Show.queueReach`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt).
- Writing the order: [`ShowRepository.setEpisodeOrder`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/ShowRepository.kt).
