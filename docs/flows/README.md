# Flows

Each page follows one thing a person does (play an episode, import their shows, download one)
from the tap to the database and back, step by step, naming the code that does each step. They're
here so a change starts from the one place a rule lives, rather than writing a second copy of it
somewhere nearer to hand: most of the duplication found in this repo was a rule rewritten by
someone who didn't know where the first one was.

The [spec](../spec.md) says what should happen; these say where it happens. They don't repeat
the spec's behaviour or values.

## Rules for these pages

- **Every step names its code** as a link to the file, with the symbol as the link text:
  [`PlaybackController.play`](../../shared/presentation/src/commonMain/kotlin/uk/co/kilfeder/damask/podcasts/presentation/playback/PlaybackController.kt).
  `FlowDocsTest` (in `architecture-tests`, part of `check`) fails when a linked file is gone or
  no longer declares the symbol (a mention isn't enough), so a rename or a move means updating
  the flow in the same change. Link a symbol whenever you name one: names in plain backticks
  aren't checked.
- **No exact values.** Thresholds, delays, sizes and counts live in the code; name the constant
  (`DEFAULT_LISTEN_THRESHOLD_FRACTION`) and link to it, rather than copying the value. The same test fails on a
  digit in the prose.
- **Rules are linked, not restated.** If a step applies a rule, link the rule and say what it
  decides, in a few words. Explaining it again here is a second copy.
- **One flow per page**, grouped by area in the folders below. A flow that crosses areas links to
  the other page instead of repeating its steps.
- **When a flow changes, its page changes in the same commit**, like the rest of `docs/`.

## Pages

### Listening

- [Finishing and autoplay](listening/finishing-and-autoplay.md)
- [Mark played and undo](listening/mark-played-and-undo.md)
- [Pause and resume](listening/pause-and-resume.md)
- [Play an episode](listening/play-an-episode.md)
- [Speed, skips and seeking](listening/speed-and-skips.md)
- [Watch an episode's video](listening/watch-video.md)

### Platforms

- [Android Auto](platforms/android-auto.md)
- [Android media session](platforms/android-media-session.md)
- [Chromecast](platforms/cast.md)
- [Desktop](platforms/desktop.md)

### Library

- [Add a feed by URL](library/add-feed-by-url.md)
- [Discover and subscribe](library/discover-and-subscribe.md)
- [Genres](library/genres.md)
- [Import from OPML](library/import-opml.md)
- [Refresh feeds](library/refresh-feeds.md)
- [Show settings](library/show-settings.md)
- [Unsubscribe and undo](library/unsubscribe-and-undo.md)

### Queues

- [A genre's queue](queues/genre-queue.md)
- [The Genres list](queues/genres-list.md)
- [In Progress](queues/in-progress.md)
- [The Shows list](queues/shows-list.md)
- [Up Next](queues/up-next.md)

### Downloads

- [Auto download and the sweep](downloads/auto-download-and-sweep.md)
- [Delete a download, and Undo](downloads/delete-and-undo.md)
- [Download an episode](downloads/download-an-episode.md)
- [Download episodes](downloads/download-episodes-selection.md)
- [The Downloads list and Download settings](downloads/downloads-list-and-settings.md)
- [Mobile data](downloads/mobile-data.md)
- [Offline, free space and keeping downloads alive](downloads/offline-and-space.md)
