# The Shows list

Every subscribed show, in the order you pick, filtered by name as you type. It's for going
straight to a show. The behaviour is in [spec › Screens](../../spec.md#screens) (Shows).

## Steps

- [`ShowsViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowsViewModel.kt)
  combines the current [`Rotation`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt),
  the typed search and the saved sort.
- It starts from [`Library.subscribedShows`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Library.kt).
  Typing in "Search your shows" (`ShowsFilter` in
  [`ShowsScreen`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/ShowsScreen.kt),
  on [`SearchField`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/SearchField.kt))
  calls [`ShowsViewModel.onQueryChange`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowsViewModel.kt);
  titles are filtered by [`matchingName`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/format/NameSearch.kt),
  the same name search as the genre sheet ("&" and "and" match each other).
- The matches are put in order by
  [`sortShows`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowsOrder.kt),
  one of the [`ShowsOrder`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowsOrder.kt)
  values. Names compare without case or a leading "The", and unnamed shows go last. The played
  orders use [`ListenHistory.lastPlayed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/ListenHistory.kt),
  the same value each row's "Last played" shows, so the order matches the words, and fall back to
  A–Z between equals.
- Each show becomes a
  [`ShowRowUi`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowsViewModel.kt)
  with its genre and
  [`lastPlayed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/format/LastPlayed.kt),
  drawn by [`ShowListRow`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/ShowListRow.kt).
- The count and sort chip sit together (`ShowsCountAndOrder`, on
  [`OrderChip`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/components/OrderChip.kt)).
  A choice calls
  [`ShowsViewModel.onOrderChange`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowsViewModel.kt),
  which saves it on this device with
  [`UserPreferencesRepository.setShowsOrder`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/UserPreferencesRepository.kt);
  the list re-sorts when the preference flows back.
- Tapping a row opens the show's page
  ([`AppViewModel.onOpenShow`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt)).

## Where rules live

- The sorts: [`sortShows`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowsOrder.kt).
- When a show was last played: [`ListenHistory.lastPlayed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/ListenHistory.kt).
- Where the sort is remembered: [`UserPreferencesRepository`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/UserPreferencesRepository.kt).
- The name filter: [`ShowsViewModel`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/shows/ShowsViewModel.kt).
