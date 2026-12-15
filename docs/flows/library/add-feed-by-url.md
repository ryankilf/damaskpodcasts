# Add a feed by URL

Pasting a feed's address, for private feeds that search can't find and public ones missing from
the directory. The feed is read and stored as a preview, like a Discover result, so you can listen
before subscribing. The behaviour is in [spec › Premium feeds](../../spec.md#premium-feeds).

## Steps

- Discover's idle state offers the link
  ([`DiscoverIdle`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/AddFeed.kt)),
  which opens [`AddFeedScreen`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/AddFeed.kt).
- Add calls
  [`AddFeedViewModel.onAdd`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/AddFeedViewModel.kt).
  [`FeedAddress.parse`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedAddress.kt)
  turns the pasted text into an address, or it's
  [`AddFeedProblem.NotALink`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/AddFeedViewModel.kt).
- A show you already subscribe to, matched by
  [`FeedUrl.same`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/sync/FeedUrl.kt),
  opens straight away in Shows.
- Otherwise [`ShowPreviews.add`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/ShowPreviews.kt)
  reads it with [`SingleShow.prepare`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/importer/SingleShow.kt), with the genre from the feed's own category,
  and maps the outcome to [`ShowAdded`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/ShowPreviews.kt). A login wall
  ([`FeedProblem.NEEDS_LOGIN`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedProblem.kt))
  becomes [`AddFeedProblem.NeedsLogin`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/AddFeedViewModel.kt);
  any other failure is
  [`AddFeedProblem.Unreadable`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/AddFeedViewModel.kt)
  with its reason ([`FeedProblemUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/FeedProblemUi.kt), worded by [`feedProblemText`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/FeedProblemText.kt)).
- A readable feed is stored unsubscribed by
  [`SingleShow.store`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/importer/SingleShow.kt).
  The ViewModel waits for the library to have it, then sets
  [`AddedFeed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/AddFeedViewModel.kt),
  and the screen opens the show's page and calls
  [`AddFeedViewModel.onOpened`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/AddFeedViewModel.kt).
- Subscribing from there is the page's Subscribe button: see
  [discover and subscribe](discover-and-subscribe.md#subscribe).

## Where rules live

- What counts as an address: [`FeedAddress.parse`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedAddress.kt).
- Reading a single feed and its genre: [`SingleShow.prepare`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/importer/SingleShow.kt).
- Reading and storing one show, for every way of adding one: [`ShowPreviews.add`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/discover/ShowPreviews.kt).
- Previewing: [`FeedRepository.saveShow`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt).
