# Discover and subscribe

Finding a show in Apple's directory, opening it to listen first, and subscribing. Subscribing from
a result doesn't ask for a genre: the show goes into Apple's genre for it, and you change that on
its page with the genre sheet. The behaviour is in [spec › Search](../../spec.md#search).

## Search

- Typing in Discover calls
  [`DiscoverViewModel.onQueryChange`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/DiscoverViewModel.kt).
  The search waits for a pause in typing (`TYPING_PAUSE_MS`) and re-runs when "Hide explicit"
  changes or on [`DiscoverViewModel.onRetry`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/DiscoverViewModel.kt).
- [`AppleDirectory.search`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/directory/AppleDirectory.kt)
  asks Apple on [`HttpClients.directory`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/net/HttpClients.kt),
  with the country from
  [`deviceRegion`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/directory/DeviceRegion.kt),
  and returns a
  [`DirectoryResult`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/directory/AppleDirectory.kt):
  found shows (results with no feed URL dropped), busy, or failed.
- The ViewModel keeps the previous results on screen while a refined search runs, and marks the
  shows you already have by matching
  [`FeedUrl.normalise`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/sync/FeedUrl.kt)
  against the library's subscribed shows. Rows are
  [`DiscoverRowUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/DiscoverUi.kt),
  drawn by [`DiscoverScreen`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/DiscoverScreen.kt).

## Open a show to listen first

- Tapping a show you have opens it in Shows
  ([`AppViewModel.onOpenShow`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt)).
  Tapping one you don't calls
  [`DiscoverViewModel.onOpen`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/DiscoverViewModel.kt).
- [`ShowPreviews.open`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/ShowPreviews.kt)
  works out the show's ID from its feed URL
  ([`ShowIds.fromFeedUrl`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/sync/ShowIds.kt)),
  so the page opens at once with Apple's details
  ([`PreviewState.Loading`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/ShowPreviews.kt)).
- On the app's scope it reads the feed with
  [`ShowPreviews.add`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/ShowPreviews.kt) and
  [`SingleShow.prepare`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/importer/SingleShow.kt), the same
  [`CandidateReader.read`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/importer/ImportCandidate.kt) [import](import-opml.md) uses. The genre comes first from Apple's
  genres through
  [`CategoryPrefill.categoryForAppleGenres`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/CategoryPrefill.kt)
  (which of them is the main one is Apple's taxonomy,
  [`AppleCategories.mainOf`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/AppleCategories.kt)),
  else from the feed's own category.
- [`SingleShow.store`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/importer/SingleShow.kt)
  stores it unsubscribed through
  [`FeedWriter.subscribe`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedWriter.kt)
  with `subscribe = false`. A show already stored keeps its genre and subscription. A feed that
  can't be read becomes
  [`PreviewState.Failed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/ShowPreviews.kt),
  and the page says why.
- [`ShowViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowViewModel.kt)
  shows the preview's header until the library has the show, then the stored show. Unsubscribed
  shows stay out of the rotation, In Progress and refresh, because
  [`Library.subscribedShows`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Library.kt)
  is what those read.

## Subscribe

- From a result: Subscribe calls
  [`DiscoverViewModel.onSubscribe`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/DiscoverViewModel.kt),
  which reads the feed and subscribes with
  [`ShowPreviews.add`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/ShowPreviews.kt)
  (the row shows a spinner): the same steps as opening one, but subscribed, in the suggested
  genre. Once read, it's stored even if you leave Discover. A feed that can't be read shows its
  reason on the row and nothing is written.
- From the show's page: Subscribe, in
  [`ShowActions`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/ShowParts.kt),
  calls [`ShowViewModel.onSubscribe`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowViewModel.kt),
  which calls
  [`ShowRepository.setSubscribed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/ShowRepository.kt);
  the show keeps the genre it was previewed in.
- Either way the genre gets a colour if it has none
  ([`assignMissingColours`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/GenreColours.kt)),
  and the library reloads, so the row says Subscribed and the show joins the rotation.
- To change the genre afterwards, the page's genre chip opens the genre sheet: see
  [genres](genres.md).

## Where rules live

- The request and what's kept from a result: [`AppleDirectory`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/directory/AppleDirectory.kt).
- Apple's genre to ours: [`CategoryPrefill.categoryForAppleGenres`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/CategoryPrefill.kt).
- Previewing versus subscribing: [`FeedRepository.saveShow`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt).
- Matching a result to a show you have: [`FeedUrl.normalise`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/sync/FeedUrl.kt).
