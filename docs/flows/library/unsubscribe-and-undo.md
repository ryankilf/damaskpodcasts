# Unsubscribe and undo

Leaving a show from its page, and taking it back from the snackbar. Unsubscribing never deletes
the show: the row stays as a tombstone, so Played keeps it and undo is just a write back. The
behaviour is in [spec › Screens](../../spec.md#screens) (Show).

## Steps

- The show page's menu,
  [`ShowMenu`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/ShowScreen.kt),
  appears only for a subscribed show. Unsubscribe calls the shell's
  [`AppIntents.onUnsubscribe`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppIntents.kt),
  handed down through
  [`ShowPageActions.onUnsubscribe`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/screens/ShowActions.kt).
- [`AppViewModel.onUnsubscribe`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt)
  writes on the database thread through
  [`ShowRepository.setSubscribed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/ShowRepository.kt),
  a synced write with a fresh HLC, leaves the page if it's on top, and posts
  [`AppMessage.Unsubscribed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt).
- The library reloads. [`Library.subscribedShows`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Library.kt)
  no longer has the show, so it leaves Up Next, every genre's queue, In Progress and Shows, while
  [`Rotation.played`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Rotation.kt)
  still lists its episodes.
- Refresh skips it from then on:
  [`FeedRepository.subscribedShowIds`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/FeedRepository.kt)
  reads only subscribed shows, and
  [`FeedRefresher.refresh`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/feed/FeedRefresher.kt)
  skips an unsubscribed one.
- Its automatic downloads go at the next sweep:
  [`DownloadRules.toDelete`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt)
  removes auto downloads of shows you've left.
- The shell's [`ShowMessages`](../../../shared/ui/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/ui/AppMessages.kt)
  shows the snackbar with Undo, long enough to use it.
- Undo calls
  [`AppViewModel.onMessageClosed`](../../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/app/AppViewModel.kt),
  which writes the show back as subscribed through the same
  [`ShowRepository.setSubscribed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/ShowRepository.kt).
  The show comes back in its old genre, with its order and history, because nothing else changed.
- Resubscribing later, from its page or by finding it again in Discover, is the same write; see
  [discover and subscribe](discover-and-subscribe.md#subscribe).

## Where rules live

- What unsubscribing writes: [`ShowRepository.setSubscribed`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/data/ShowRepository.kt).
- Who still sees the show: [`Library.subscribedShows`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/rotation/Library.kt) (everything but Played).
- What happens to its downloads: [`DownloadRules.toDelete`](../../../shared/core/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/core/downloads/DownloadRules.kt).
