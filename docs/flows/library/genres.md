# Genres

Putting a show in a genre, and making, renaming, recolouring and deleting genres. Every show is in
exactly one genre; Uncategorised is built in and can't be changed. There's no merging, by choice.
The behaviour is in [spec › Core concepts](../../spec.md#core-concepts) and
[spec › Screens](../../spec.md#screens) (Manage categories, Category queue, Show).

## Put a show in a genre

- On a subscribed show's page, the genre chip
  ([`GenreMenuChip`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/ShowParts.kt))
  opens the genre sheet through
  [`CategoryPicker`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/CategorySheet.kt),
  the one sheet Import's review uses too.
- The sheet lists
  [`Library.categoryOptions`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/CategoryOptionUi.kt),
  A–Z with Uncategorised last, filtered as you type by
  [`matching`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/CategoryOptionUi.kt).
- Picking one calls
  [`ShowViewModel.onGenreChange`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowViewModel.kt),
  which writes
  [`ShowRepository.setCategory`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/ShowRepository.kt).
- On import the genre is chosen per row before anything is written; see
  [import from OPML](import-opml.md). From Discover it's Apple's genre; see
  [discover and subscribe](discover-and-subscribe.md).

## Create a genre

- In the sheet on a show's page, typing a name no genre has (whatever its case;
  [`newGenreName`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/CategoryOptionUi.kt))
  offers a create row, passed in as
  [`CreateGenre`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/ShowActions.kt),
  starting in [`Library.nextHue`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/CategoryOptionUi.kt),
  the least-used colour. Creating calls
  [`ShowViewModel.onCreateGenre`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowViewModel.kt),
  which hands over to
  [`GenreEditor.create`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenreEditor.kt)
  to make the genre (by the same checks as New genre) and moves the show into it in one write.
- On Manage genres, New genre opens the name dialog
  ([`GenreEditDialogs`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/GenreEditing.kt),
  [`CategoryNameDialog`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/CategoryDialogs.kt))
  and calls [`GenreEditor.onCreate`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenreEditor.kt).
- Both end in
  [`GenreRepository.create`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/GenreRepository.kt):
  a random ID, the trimmed name and the chosen colour, as synced writes.

## Rename, recolour and delete

- The genre's menu, [`GenreMenu`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/GenreEditing.kt),
  is on each row of Manage genres
  ([`ManageGenresScreen`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/ManageGenresScreen.kt))
  and on a genre's own page
  ([`GenreQueueScreen`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/GenreQueueScreen.kt)),
  and not on Uncategorised
  ([`ManagedGenreUi.isSystem`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/ManageGenresViewModel.kt)).
- Both screens' ViewModels delegate to the one
  [`GenreEdits`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenreEditor.kt)
  implementation, [`GenreEditor`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenreEditor.kt),
  which writes on the app's scope so a delete finishes after the page closes.
- Change colour opens
  [`GenreColourSheet`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/GenreColourSheet.kt)
  and calls [`GenreEditor.onColourChange`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenreEditor.kt),
  then [`GenreRepository.setColour`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/GenreRepository.kt).
  Only [`PickableHues`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/ManageGenresViewModel.kt)
  are offered.
- Rename calls [`GenreEditor.onRename`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenreEditor.kt)
  (a blank name is ignored), then
  [`GenreRepository.rename`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/GenreRepository.kt).
- Delete asks first in
  [`DeleteCategoryDialog`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/CategoryDialogs.kt),
  then [`GenreEditor.onDelete`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenreEditor.kt)
  calls [`GenreRepository.delete`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/GenreRepository.kt),
  which only tombstones the genre. Its shows aren't rewritten: with the genre gone from the
  snapshot, [`Library.effectiveCategory`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Library.kt)
  puts them in Uncategorised. On a genre's page the dialog's `onLeave` closes the page.

## Where a genre's colour comes from

- Colours are stored as [`GenreColour`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt);
  a new or uncoloured genre gets
  [`GenreColour.leastUsed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt).
- A genre with no colour gets one when it first has a show:
  [`assignMissingColours`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/GenreColours.kt)
  runs inside every write that can put a show in a genre
  ([`FeedRepository.subscribe`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt),
  [`ShowRepository.setCategory`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/ShowRepository.kt),
  [`ShowRepository.setSubscribed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/ShowRepository.kt)),
  and once at start-up from
  [`GenreRepository.assignMissingColours`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/GenreRepository.kt)
  for anything synced in without one. Which genres qualify is
  [`selectNeedingColour`](../../../shared/core/src/commonMain/sqldelight/uk/co/kilfeder/damask/podcasts/core/db/Category.sq).
- Presentation turns the stored colour into a
  [`GenreHue`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/GenreHue.kt)
  (grey for Uncategorised or none), and the UI turns that into tones with
  [`genreTones`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/theme/GenreTones.kt).

## Where rules live

- Genre writes: [`GenreRepository`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/GenreRepository.kt) and [`ShowRepository.setCategory`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/ShowRepository.kt).
- Where a deleted genre's shows go: [`Library.effectiveCategory`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Library.kt).
- Colour assignment: [`assignMissingColours`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/GenreColours.kt) and [`GenreColour.leastUsed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/model/Show.kt).
- The order genres are listed in for choosing: [`Library.sortedCategories`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/genres/CategoryOptionUi.kt).
- A genre's queue order: see [a genre's queue](../queues/genre-queue.md).
