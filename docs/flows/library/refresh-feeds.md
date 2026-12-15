# Refresh feeds

Checking every subscribed show's feed for new episodes, and storing what changed. Feeds are read
on the device; nothing of ours sits in between. The behaviour is in
[spec › Core concepts](../../spec.md#core-concepts) (Retention and show type) and
[feeds › Refresh](../../feeds.md#refresh-feedrefresher).

## What starts a refresh

- Pulling down on Home, or Check now on its empty state, calls
  [`HomeViewModel.onRefresh`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/home/HomeViewModel.kt),
  which hands it to
  [`FeedRefreshes.refresh`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/FeedRefreshes.kt):
  it ignores a second ask while one is running, shows Home's spinner whoever started it, and calls
  [`AppGraph.refreshFeeds`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppGraph.kt).
- On desktop, Library › Check for new episodes in
  [`DesktopMenuBar`](../../../shared/ui/src/jvmMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/DesktopMenuBar.kt),
  or its shortcut (Command R on a Mac, Ctrl R elsewhere), asks
  [`AppViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt)
  through its
  [`RefreshIntents`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/FeedRefreshes.kt),
  which hands it to `FeedRefreshes.refresh` too, since a mouse can't pull down.
- [`FeedRefreshes.start`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/FeedRefreshes.kt),
  from the graph's start, does the same by itself when the last check is older than `STALE_AFTER_MS`:
  when the app opens, then looking every `LOOK_EVERY_MS` while it runs, and never while offline.
  It's how a desktop, where nothing can be pulled, sees new episodes at all.
- Reaching the end of a show's page, or switching a show or a genre to oldest first, loads those
  shows whole through
  [`AppGraph.loadWholeShows`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppGraph.kt)
  (see [show settings](show-settings.md) and [a genre's queue](../queues/genre-queue.md)): the
  next section's steps, but with no cache headers, following the feed's next-page links.

## Steps

- Both entry points run the refresher on the database thread, so its writes are serialised while
  the network calls overlap: [`FeedRefresher.refreshAll`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedRefresher.kt)
  takes the subscribed shows from
  [`FeedRepository.subscribedShowIds`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt)
  and fans out through
  [`fetchEach`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedFanOut.kt),
  [`FEED_CONCURRENCY`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedFanOut.kt)
  at a time.
- For each show, [`FeedRefresher.refresh`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedRefresher.kt)
  skips unsubscribed ones: it reads where the feed is and the cache headers saved last time with
  [`FeedRepository.feedSource`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt),
  then reads the feed with [`FeedReader.read`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedReader.kt),
  the one reader import and Discover use too.
- [`FeedFetcher.fetch`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedFetcher.kt)
  sends a conditional request on
  [`HttpClients.feeds`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/net/HttpClients.kt),
  the shared client with its timeouts, user agent and
  [`retryTransientFailures`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/net/HttpClients.kt).
- A plain `http://` address is tried over HTTPS first by
  [`upgradeHttpToHttps`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/net/HttpsUpgrade.kt),
  falling back to the original if that fails. The stored URL is never rewritten for it.
- The fetcher follows redirects itself, up to its `MAX_REDIRECTS`. Which statuses are redirects,
  and which are permanent, is decided by
  [`isRedirect`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/net/HttpFailures.kt)
  and [`isPermanent`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/net/HttpFailures.kt);
  an upgrade to HTTPS alone isn't a move ([`FeedUrl.same`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/sync/FeedUrl.kt)).
- The response becomes a
  [`FetchResult`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedFetcher.kt),
  which the reader turns into a [`FeedRead`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedReader.kt): read, not modified, or unreadable.
  Errors are named once, as a [`FeedProblem`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedProblem.kt), in
  [`describeStatus`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedProblem.kt)
  and [`describeNetworkFailure`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedProblem.kt),
  never with the URL; the stored feed status keeps its name, for diagnosis. A login wall is
  [`needsLogin`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/net/HttpFailures.kt).
- Not modified: [`FeedRepository.recordNotModified`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt)
  notes the time, which Home shows as when feeds were last checked
  ([`AppGraph.lastChecked`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppGraph.kt),
  from [`LibraryRepository.observeLastChecked`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/LibraryRepository.kt)).
- Unavailable or failed: [`FeedRepository.recordProblem`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt)
  stores a [`FeedStatus`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt)
  and the short reason. Nothing is deleted.
- Fetched: the reader parses it with [`FeedParser.parse`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedParser.kt)
  (a parse error is recorded as failed). A permanent redirect, or a different
  [`FeedDocument.newFeedUrl`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedDocument.kt),
  moves the show with
  [`FeedRepository.moveFeed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt),
  keeping its ID; an announced move also drops the old cache headers.
- [`FeedWriter.apply`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedWriter.kt)
  stores it in one transaction:
  [`FeedRepository.writeFeed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt)
  writes the channel, its categories, every episode and the new cache headers, through queries such as
  [`upsertEpisode`](../../../shared/core/src/commonMain/sqldelight/uk/co/kilfeder/damask/podcasts/core/db/Feed.sq);
  then it prunes and notes whether the feed offered more than it kept
  ([`FeedRepository.setReach`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt)).
- Pruning is the writer's call: it asks [`Retention.episodesToPrune`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/retention/Retention.kt),
  which keeps everything for a whole show ([`Show.wholeFeed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt)),
  else as far back as [`Show.queueReach`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt),
  plus anything pinned, about the show as stored
  ([`FeedRepository.cachedShow`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt)),
  and [`FeedRepository.deleteEpisodes`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt)
  drops the rest. Only the feed cache is pruned.
- Loading a show whole is
  [`FeedRefresher.loadWhole`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedRefresher.kt):
  [`FeedReader.read`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedReader.kt) with all pages, the feed with no cache headers, then each next
  page in turn, up to its `MAX_FEED_PAGES`. Only when every page came is the
  show marked whole; otherwise it still has more, and its page offers it again.
- The writes change what
  [`AppGraph.library`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppGraph.kt)
  watches, so every list reorders with no further work; the download sweep reacts to the same
  change.

## Where rules live

- How many feeds at once: [`FEED_CONCURRENCY`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedFanOut.kt).
- What a status or failure means: [`describeStatus`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedProblem.kt). Its wording: [`feedProblemText`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/FeedProblemText.kt).
- Timeouts, retries and the user agent: [`HttpClients`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/net/HttpClients.kt).
- Asking for an address securely: [`secureUrl`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/net/HttpsUpgrade.kt).
- Reading a feed and its later pages: [`FeedReader`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedReader.kt).
- Moves: [`FeedRefresher`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedRefresher.kt). What a fetch writes and keeps: [`FeedWriter`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedWriter.kt), on [`FeedRepository`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt).
- What is kept: [`Retention`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/retention/Retention.kt) and [`Show.queueReach`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt).
