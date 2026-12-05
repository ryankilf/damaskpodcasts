# The Genres list

The Genres tab: every genre that has shows, least recently played first, each with the covers of
the shows that come next in its queue. Like every list it's worked out from the snapshot, so it
reorders as you listen. The behaviour is in
[spec › Ordering rules](../../spec.md#ordering-rules) (Categories list) and
[spec › Screens](../../spec.md#screens) (Categories).

## Steps

- [`GenresViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenresViewModel.kt)
  maps each new [`Rotation`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt)
  to rows.
- [`genresWithShows`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenresViewModel.kt)
  takes [`Rotation.genres`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt),
  ordered by [`leastRecentlyListened`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Orderings.kt),
  and hides genres with no subscribed shows. The car lists the same
  ([`CarLibrary`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/car/CarLibrary.kt)).
- Each row is a [`GenreRowUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenresViewModel.kt):
  the genre as [`Library.managed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/ManageGenresViewModel.kt)
  gives it, when it was last played
  ([`lastPlayed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/format/LastPlayed.kt)),
  and up to [`COVER_COUNT`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenresViewModel.kt)
  covers.
- The covers come from
  [`Rotation.coverShows`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt):
  the shows whose episodes come next in the genre's queue, then its other shows least recently
  played first if the queue runs dry. It reads the lazy queue only as far as it needs.
- [`GenresScreen`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/GenresScreen.kt)
  draws the rows, with the stack from
  [`CoverStack`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/CoverStack.kt).
  Tapping one opens [a genre's queue](genre-queue.md); the tune icon opens Manage genres (see
  [genres](../library/genres.md)).

## Where rules live

- The genres' order: [`Rotation.genres`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt).
- Which genres are listed: [`genresWithShows`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenresViewModel.kt).
- Which covers: [`Rotation.coverShows`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt).
