# Import from OPML

Bringing your shows over from another app: you pick an OPML file, every feed in it is read, you
confirm or change each show's genre, and the ones you tick are subscribed. Nothing is written until
you confirm. The behaviour is in the [spec › Core concepts](../../spec.md#core-concepts) (Assignment)
and [spec › Screens](../../spec.md#screens) (Import); the pipeline is in [feeds](../../feeds.md).

## Steps

- Settings, or an empty Home or Shows, opens Import, which starts on the choose-a-file state,
  [`ImportUiState.ChooseFile`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/importer/ImportViewModel.kt).
- The button launches the platform's file picker, limited to OPML and XML files, and hands the
  file's text to the ViewModel:
  [`ImportScreen`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/ImportScreen.kt) calls
  [`ImportViewModel.onFileChosen`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/importer/ImportViewModel.kt).
- The ViewModel runs the importer on the database thread
  ([`AppGraph.onDbSuspend`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppGraph.kt)),
  so network fetches overlap while every write stays on one thread.
- [`OpmlImporter.prepare`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/importer/OpmlImporter.kt)
  parses the file with [`Opml.parse`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/importer/Opml.kt):
  every outline with a feed URL, at any depth, with duplicates dropped by
  [`FeedUrl.normalise`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/sync/FeedUrl.kt).
  A file that isn't OPML throws a `FeedParseException`, which becomes
  [`ImportUiState.Failed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/importer/ImportViewModel.kt).
- Apple's top-level genres and their mapping rows are seeded, once and idempotently, by
  [`CategoryPrefill.seedAppleCategories`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/CategoryPrefill.kt).
- Every feed is fetched through
  [`fetchEach`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedFanOut.kt),
  [`FEED_CONCURRENCY`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedFanOut.kt)
  at a time, the same fan-out [refresh](refresh-feeds.md) uses. Each feed is read by
  [`CandidateReader.read`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/importer/ImportCandidate.kt)
  through [`FeedReader.read`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedReader.kt), the one reader refresh uses too;
  a failure keeps the row, with its [`FeedProblem`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedProblem.kt), put into words on the row by
  [`feedProblemText`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/FeedProblemText.kt).
- As each feed comes back, the importer tells its
  [`ImportListener`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/importer/OpmlImporter.kt);
  the ViewModel's `ReadTracker` turns that into
  [`ImportUiState.Working`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/importer/ImportViewModel.kt)
  with a count and the latest cover ([`LatestShowUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/importer/ImportViewModel.kt)).
- Each show's genre is prefilled by
  [`CategoryPrefill.prefillCategory`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/CategoryPrefill.kt):
  the feed's first category, cleaned up by
  [`AppleCategories.normalise`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/AppleCategories.kt),
  looked up with
  [`selectPrefill`](../../../shared/core/src/commonMain/sqldelight/uk/co/kilfeder/damask/podcasts/core/db/AppleCategoryMap.sq),
  else Uncategorised.
- The candidates come back sorted by title as
  [`ImportCandidate`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/importer/ImportCandidate.kt)s,
  and the ViewModel builds
  [`ImportUiState.Review`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/importer/ImportViewModel.kt):
  one [`ImportRowUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/importer/ImportViewModel.kt)
  per show, ticked unless its feed failed, with every genre from
  [`Library.categoryOptions`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/CategoryOptionUi.kt).
- Each row's genre button opens the shared genre sheet,
  [`CategoryPicker`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/CategorySheet.kt)
  (without the create row here), and a choice goes to
  [`ImportViewModel.onCategoryChanged`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/importer/ImportViewModel.kt),
  which also recolours the row's placeholder tile. Ticks go to
  [`ImportViewModel.onSelectionChanged`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/importer/ImportViewModel.kt)
  and [`ImportViewModel.onSelectAllChanged`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/importer/ImportViewModel.kt).
- Subscribe calls
  [`ImportViewModel.onConfirm`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/importer/ImportViewModel.kt),
  which hands the ticked rows to
  [`OpmlImporter.confirm`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/importer/OpmlImporter.kt),
  reporting progress as it goes.
- Each show is written by
  [`FeedWriter.subscribe`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedWriter.kt)
  in one transaction:
  its ID from [`ShowIds.fromFeedUrl`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/sync/ShowIds.kt),
  the show row ([`FeedRepository.saveShow`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt)),
  then the feed already read through
  [`FeedWriter.apply`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedWriter.kt)
  (see [refresh](refresh-feeds.md) for what that writes), and the genre's colour if it has none
  ([`assignMissingColours`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/GenreColours.kt)).
  A show whose feed failed is subscribed without episodes; the next refresh retries it.
- When it's done the state is
  [`ImportUiState.Done`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/importer/ImportViewModel.kt);
  the screen calls
  [`AppViewModel.onImportFinished`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt),
  which goes to Home and says how many shows were added, then resets with
  [`ImportViewModel.onStartAgain`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/importer/ImportViewModel.kt).
- The writes change the tables
  [`AppGraph.library`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppGraph.kt)
  watches, so Home, Genres and Shows fill in with no refresh.

## Where rules live

- Which outlines count, and de-duplication: [`Opml.parse`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/importer/Opml.kt).
- How many feeds at once: [`FEED_CONCURRENCY`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedFanOut.kt).
- The genre prefill: [`CategoryPrefill.prefillCategory`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/CategoryPrefill.kt) and [`AppleCategories`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/AppleCategories.kt).
- What subscribing writes: [`FeedWriter.subscribe`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedWriter.kt).
- The genre sheet: [`CategoryPicker`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/CategorySheet.kt).
