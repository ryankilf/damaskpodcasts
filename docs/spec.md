# Podcast App — v1 Spec

Nov 26, 2026 (search and compliance revised Nov 27; free, no account, Apple directory search: revised Nov 28; sync planned again: Nov 30) · @Ryan Kilfedder

## Purpose

A free, closed-source podcast player that brings neglected categories back into rotation automatically, so a single category doesn't swallow your listening.

- **Replaces Pocket Casts.** Its category grouping (Smart Folders) is paywalled.
- **Fills a gap.** AntennaPod and Podcast Addict both import OPML, but they need manual tagging, and AntennaPod has only one queue. Neither app rotates categories.
- **Nothing to run.** No servers, no accounts. Feeds, audio and artwork come straight from podcast hosts to the device, and search goes straight to Apple's podcast directory. It isn't expected to make money, so it mustn't cost any either.

## Scope

Every build is local-only with no account. The private build is for dogfooding; v1, the first public release, is the same app with store listings and the age gate. iOS comes in v2. Sync with a server is planned but not built yet (see Sync).

| Release | In scope |
| --- | --- |
| Private build (Android, desktop) | OPML import from Pocket Casts; category assignment; Up Next, Categories, category queues; In Progress, Now Playing, Played; stream and download; resume position; search Apple's podcast directory; local storage with SQLDelight; Android Auto (Media3 browse tree: Up Next, In progress, Categories, Shows; see playback.md › Android Auto); Chromecast from Android, to Google's default receiver (see playback.md › Chromecast); video podcasts on Android, streamed only (see playback.md › Video) |
| v1: first public release | Everything in the private build, free, with no account; 18+ store rating with store age signals; UK launch first |
| v2 | Android Automotive OS (standalone); iOS player and CarPlay (requires Apple's CarPlay audio entitlement). iOS platform pieces (audio, CarPlay) are written in Swift behind small Kotlin interfaces |
| Later | Chapters; skip-silence; perhaps sync through Supabase as a paid add-on |

## Core concepts

One rule orders everything: **unfinished first, then least recently played (LRP).**

- **Category.** Each show belongs to exactly one category. Categories are yours to create, rename, recolour or delete; Apple's top-level list is only the starting set. Multi-category membership would let heavily tagged shows win the rotation more often.
- **Assignment.** On import, the user must confirm or change each show's category. The suggestion is prefilled by mapping the feed's first `itunes:category` and subcategory through `apple_category_map`.
- **Played state belongs to the episode.** It is the same however you reached the episode, whether from Up Next, a category queue or Played.
- **LRP primitive.** For any group of episodes, `lastListened(group)` = the latest time any episode in that group passed the listen threshold. A group never listened to sorts first. The same primitive runs over categories (Up Next and the Categories list) and over shows (inside a category queue).

**Categories and language.** Feeds write `itunes:category` as a fixed English key from Apple's list, whatever language the show is in. The key is used only to look up a prefill in `apple_category_map` and is never displayed. Legacy or misspelled values are normalised before that lookup. The show's spoken language comes from the separate `<language>` tag and plays no part in rotation.

**Subcategories.** Categories are flat, with no hierarchy. The feed's full category and subcategory list is stored per show in `show_feed_category`, but only the import prefill reads it. To split a niche out (for example News / Politics), create a top-level category for it and add a mapping row. A later version could turn the stored values into tags or a hierarchy without having to re-fetch any feeds.

**Unplayed is not a backlog.** New episodes arrive faster than anyone could listen, so the app never treats unplayed episodes as a to-do list. Shows default to newest-first, and a show switched to oldest-first starts from its oldest episode, as the user chose. There are no unplayed counts or badges, and new subscriptions have no "start from" step.

**Retention and show type.** A show's defaults come from its feed's `itunes:type`, and any show can override them. Episodic shows (the default) play newest-first and keep the latest 10 episodes, which is also as far back as Up Next and a genre's queue reach into them (played or not). Serial shows, meant to be heard in order like chapters, play oldest-first and keep every episode; so do shows listed oldest first, by the show or by its genre. Retention is applied when the feed is fetched and doesn't affect what's still on the server. **Reaching the end of a show's page loads the rest:** when the feed offered more than was kept, the page's end shows a spinner while the whole feed is read, following its next-page links (RFC 5005's `atom:link rel="next"`, which about a third of feeds have), and from then on that show keeps every episode. Switching a show or a genre to oldest first loads its shows the same way. The queues still reach only the latest 10 of an episodic show. **Pinned episodes are never pruned:** that covers anything currently in progress (expired in-progress episodes lose this protection), any download you asked for or kept (auto downloads aren't pinned), and the minimal record the Played screen needs, whatever the keep setting says.

**Deleting categories.** Any category can be deleted, after a confirmation; its shows move to Uncategorised (nothing is rewritten: a show whose category is gone counts as Uncategorised). There's no merge: to fold one category into another, move its shows, then delete it. A built-in **Uncategorised** category (`is_system`) can't be renamed or deleted. It catches any show whose category is missing or tombstoned, which can happen if another device deleted it concurrently, and it takes part in the rotation like any other category.

## Episode lifecycle

An episode has three states. The 30% mark is an event that updates the rotation; it does not change the episode's state.

&#91;embedded content: episode lifecycle · 3 states, 1 rotation event\]

An unplayed episode can also be marked played directly. Marking the episode that's playing leaves it playing (it stays played, whatever you hear after); holding the Played tick marks it played and plays the next episode in the queue it came from. Marking an episode unplayed resets its position to 0, so it starts again from the beginning and stops counting towards the rotation.

## Finishing and autoplay

**Finished.** Audio always plays to the true end of the stream; nothing gets cut short. An episode is finished, and therefore played, when playback reaches the end of the stream, **or** when playback stops with 2 minutes or less remaining. Stopping includes pausing, stopping, switching episodes and closing the app.

- The tail is a setting, default 2 minutes; 0 means "only the true end counts".
- It's evaluated when playback stops, never continuously, so an episode isn't marked finished while you're still listening.
- With an unknown duration, only the end of the stream counts.

**Autoplay.** Each episode plays in the context it was started from, and the context decides what follows. The context is stored with the in-progress episode, so resuming from In Progress continues where you started.

| Started from | When it finishes, autoplay plays |
| --- | --- |
| Up Next | The next Up Next item, recomputed at that point so the category just heard has moved to the back |
| A category queue | The next item in that category queue |
| A show's page | The show's next episode in its own order (oldest-first for serial shows, newest-first otherwise) |
| Search, Played, a shared link | Nothing; playback stops |

Offline, autoplay skips to the next episode in the context that can play (see Storage › Offline).

- An **Autoplay** switch (on by default, per device), in Settings › Listening and as an icon at the top of Now Playing beside Cast; both are the same setting. Off, an episode that reaches its end stops there.
- **Speed is remembered on this device:** the last speed you chose applies to every episode, including after a restart. It isn't per show, and it doesn't sync.
- Both only stop autoplay at the end of an episode. Mark played and a car's Next still move on, because you asked.
- Serial shows don't override the context: a serial heard via Up Next continues with Up Next. Serials are normally listened to from their show page anyway.

## Screens

The home screen leads with what you've started, then the cross-category rotation.

| Screen | Contents | Order |
| --- | --- | --- |
| Home: In Progress | Episodes started but not played and touched within the last 6 months (serial shows never expire) | Most recently played first |
| Home: Up Next | One episode per category, repeated to fill; excludes in-progress episodes | Categories by LRP |
| Categories | List of categories, each opening its queue | LRP first |
| Category queue | A ⋮ in its bar has the same Change colour, Rename and Delete as Manage categories (not on Uncategorised; deleting goes back to Categories). Like a show's page: the next shows' covers stacked, the category's name, "Last played … · N shows", and a patterned Resume / Play button that plays through the category from the start of its queue (it plays in place). Then the category's in-progress episodes, then Up next with an order chip: Variety (one episode per show, interleaved, shows least recently played first), Newest first or Oldest first (every unplayed episode by date). The order is per category and synced; it is also the order Home's Up Next takes that category's episodes in, and what autoplay plays next within it | In-progress first, then the category's order |
| Manage categories | From the tune icon on Categories: every category with its colour (tap the dot to change), chip and show count; Change colour, Rename and Delete in its ⋮ (deleting moves its shows to Uncategorised, after asking); New category. Uncategorised is grey and fixed | A–Z, Uncategorised last |
| Shows | Every subscribed show, with its category and when it was last played; "Search your shows" filters by name as you type. A sort chip beside the count picks the order, remembered on the device. Each opens its page | A–Z (default), Z–A, Recently played, or Least recently played (never played first); names ignore a leading "The", unnamed shows go last, and played orders fall back to A–Z |
| Show | Artwork, name, author, how often it publishes ("Weekly · Last played today", exact values on long press; no episode count, as we can't know it) and a category chip that moves it to another category. A patterned button resumes the episode in progress ("Resume · 32 min left") or plays the next unplayed one ("Play · 47 min"); it never names the episode, and that episode is highlighted in the list. The description shows three lines, and More opens the rest in place. Episodes carry an order chip (Newest first / Oldest first), which is also the order the show plays in; oldest first, the list opens at the first unplayed episode. Played episodes are dimmed, read "Played · 52 min" and have a replay button. The ⋮ menu has Copy feed URL and Unsubscribe | The show's order |
| Now Playing | The current episode, held until it is played. Starting another episode leaves this one in In Progress at its saved position. Tapping an episode row opens it, as an ordinary screen with the top bar and tabs, without playing it; play buttons (on rows, the show page, the player) play in place and never open anything. Play on an episode's screen starts it from wherever it was opened (Up Next, its category, its show); while something is loaded, a mini-player sits above the tabs. Show notes open from the peek at the bottom as their own screen, with every link also listed under Links | — |
| Downloads | Settings › Downloads: what's downloading, every download and every temporary copy, with the space they use (see Storage › The Downloads list) | Most recently downloaded first |
| Played | Log of every play session, finished episodes included; supports re-listening and undoing an accidental mark-played | Newest first |
| Import | OPML file, then a confirm-or-change category list, one row per show | Alphabetical |
| Discover | Search: results from Apple's podcast directory, with their artwork; "Hide explicit" applies. Tapping a show opens its page to listen first; Subscribe adds it in Apple's category for it | Apple's order |

Design work lives in the [screen flow board](https://claude.ai/artifact/AEBbsBe7TLKUWNa2QKms3Q) and the [Podcast App design system](https://claude.ai/artifact/EZHMHvdS5nqQch8gN5a4SK).

### Motion

Moving between screens fades through: the old screen fades out (90ms), then the new one fades in (210ms), so the two never overlap. On one-pane layouts every screen change fades; on two-pane layouts changing tab fades the whole layout, and the detail pane fades on its own when the selection changes (a category, a show, the playing episode, its notes). On one-pane layouts the heading is part of the screen and fades with it, so the old screen never jumps when the new one has a different heading (or none). The mini-player and the tabs stay still. Every play button swaps between play and pause with a quick fade-through: the old icon fades out (60ms), then the new one fades and grows in (120ms), centred, never overlapping (`PlayPauseCrossfade`). Android's animation scale (including "Remove animations") applies, as Compose follows it. Timings are in `theme/Motion.kt`; the helper is `components/FadeThrough.kt`.

## Ordering rules

Every list is built by round-robin over groups sorted by LRP. Ordering is computed at read time, so listening reorders everything with no state to update.

**Up Next**

1. Sort categories by `lastListened` ascending; categories never listened to come first.
2. From each category, take its best candidate: run the category-queue rule below and take the first item that isn't in progress.
3. Emit one candidate per category in that order. Repeat for further rounds to fill the list.

Up Next is generated lazily, one page at a time. Generation stops when the page is full, or when a full round across every category adds nothing.

**Category queue**

1. The category's in-progress episodes, most recently played first.
2. Then sort the category's shows by `lastListened` ascending.
3. Each show offers one episode: its newest or oldest unplayed episode, depending on that show's setting (default: newest for episodic shows, oldest for serial).
4. Round-robin across shows, repeated to fill the queue.

A category queue is also generated a page at a time. Generation stops when the page is full, or when a full round across the category's shows adds nothing.

**Categories list:** categories by `lastListened` ascending. Each row shows a stack of up to three covers: the shows whose episodes come next in that category's queue, front first, then its other shows by LRP if the queue runs dry. The pictures change only as you listen, never at random.

**Worked example.** History was last listened to 9 days ago, Politics 2 days ago, and Tech 4 hours ago. Up Next leads with a History episode, then Politics, then Tech. If you pass 30% on the History episode, History becomes the freshest category. Up Next then reorders to Politics, Tech, History.

## Data model

The full feed cache stays on each device and is re-fetched there. What syncs is user state, plus a minimal record of every episode that has position or played state, so the Played screen survives on other devices and after a reinstall, even once the episode has left its feed.

- **Show IDs** are UUIDs: the UUIDv5 of the feed URL at first subscription, fixed for life. The URL itself can change.
- **Episodes** are keyed by `(show_id, guid)`. There's no derived episode UUID.
- **`hlc` columns** hold hybrid logical clock timestamps (see Sync).
- **Server copies** of the synced tables add `user_id` and `server_seq`.

The schema below is the local SQLDelight one.

```sql
-- ===== Synced: user state =====

CREATE TABLE category (
  id          TEXT PRIMARY KEY,          -- UUID
  name        TEXT NOT NULL,             -- user-editable; seeded from Apple's top level
  is_system   INTEGER NOT NULL DEFAULT 0, -- 1 = Uncategorised: can't be renamed or deleted
  deleted     INTEGER NOT NULL DEFAULT 0, -- tombstone
  hlc         INTEGER NOT NULL           -- last write wins, per record
);

-- Drives the import prefill only. Seeded from Apple's list; user-editable.
-- A row with a subcategory beats the '' (any) row for the same category.
CREATE TABLE apple_category_map (
  apple_category     TEXT NOT NULL,             -- e.g. 'News'
  apple_subcategory  TEXT NOT NULL DEFAULT '',  -- e.g. 'Politics'; '' = any
  category_id        TEXT NOT NULL REFERENCES category(id),
  deleted            INTEGER NOT NULL DEFAULT 0,  -- tombstone
  hlc                INTEGER NOT NULL,
  PRIMARY KEY (apple_category, apple_subcategory)
);

CREATE TABLE show (
  id             TEXT PRIMARY KEY,       -- UUIDv5(first feed_url); fixed for life
  feed_url       TEXT NOT NULL,          -- current URL; mutable; a secret for private feeds
  feed_url_norm  TEXT NOT NULL,          -- normalised; the sync server spots duplicates by it
  category_id    TEXT NOT NULL REFERENCES category(id),  -- exactly one
  episode_order  TEXT,                   -- NEWEST | OLDEST; NULL = auto from itunes:type
  subscribed     INTEGER NOT NULL DEFAULT 1,             -- 0 = unsubscribed (tombstone)
  hlc            INTEGER NOT NULL
);

-- Minimal record for any episode with position or played state; lets Played outlive the feed.
CREATE TABLE episode_meta (
  show_id          TEXT NOT NULL,
  guid             TEXT NOT NULL,
  title            TEXT NOT NULL,
  published_at     INTEGER NOT NULL,
  duration_ms      INTEGER,              -- player-reported only; the feed's duration stays local
  hlc              INTEGER NOT NULL,
  PRIMARY KEY (show_id, guid)
);

-- Position and played state live in separate tables: each is plain row-level LWW.
CREATE TABLE episode_position (
  show_id      TEXT NOT NULL,
  guid         TEXT NOT NULL,
  position_ms  INTEGER NOT NULL,
  duration_at_save_ms  INTEGER,      -- length of the copy the position was saved on (ad insertion guard)
  play_context  TEXT,                -- UP_NEXT | GENRE:<id> | SHOW:<id> | NONE; drives autoplay
  hlc          INTEGER NOT NULL,
  PRIMARY KEY (show_id, guid)
);

CREATE TABLE episode_played (
  show_id  TEXT NOT NULL,
  guid     TEXT NOT NULL,
  played   INTEGER NOT NULL,             -- 1 = played, 0 = marked unplayed
  played_by  TEXT,                       -- FINISHED | MARKED; only FINISHED counts for rotation
  hlc      INTEGER NOT NULL,
  PRIMARY KEY (show_id, guid)
);

-- Listening-time counters. Each device writes only its own rows, so LWW is exact
-- and totals are sums across devices. Recorded from v1; no stats screen yet.
CREATE TABLE listen_stats (
  device_id    TEXT NOT NULL,
  day          TEXT NOT NULL,            -- device-local date, 'YYYY-MM-DD'
  category_id  TEXT NOT NULL,
  wall_ms      INTEGER NOT NULL,         -- real time spent listening
  content_ms   INTEGER NOT NULL,         -- audio covered (2x speed = double wall_ms)
  hlc          INTEGER NOT NULL,
  PRIMARY KEY (device_id, day, category_id)
);

-- ===== Local only: re-derived from feeds =====

CREATE TABLE show_feed (
  show_id      TEXT PRIMARY KEY REFERENCES show(id),
  title        TEXT NOT NULL,
  image_url    TEXT,                     -- channel itunes:image
  itunes_type  TEXT,                     -- episodic | serial; drives the auto defaults
  author       TEXT,                     -- channel itunes:author, for the show page
  description  TEXT,                     -- channel description (or itunes:summary), for the show page
  whole_feed   INTEGER NOT NULL DEFAULT 0, -- 1 = the whole show was loaded: keep every episode
  has_more     INTEGER NOT NULL DEFAULT 0  -- 1 = the last fetch offered episodes that weren't kept
);

-- Every category the feed declares, as written. Input for the prefill and any future tags.
CREATE TABLE show_feed_category (
  show_id            TEXT NOT NULL REFERENCES show(id),
  position           INTEGER NOT NULL,   -- order in the feed
  apple_category     TEXT NOT NULL,
  apple_subcategory  TEXT NOT NULL DEFAULT '',
  PRIMARY KEY (show_id, position)
);

CREATE TABLE episode (
  show_id        TEXT NOT NULL REFERENCES show(id),
  guid           TEXT NOT NULL,
  title          TEXT NOT NULL,
  published_at   INTEGER NOT NULL,
  enclosure_url  TEXT NOT NULL,
  image_url      TEXT,                   -- item itunes:image; null = use show's
  duration_ms    INTEGER,                -- feed value; episode_meta holds the player's
  download_path  TEXT,                   -- unused since schema 12 (the download table)
  notes_html     TEXT,
  video_url      TEXT,
  enclosure_length INTEGER,              -- declared bytes, for size estimates
  enclosure_type TEXT,                   -- video/* = video only: can't be downloaded
  PRIMARY KEY (show_id, guid)
);

-- Local only, per device, never synced (schema 12)
CREATE TABLE download (
  show_id, guid,                         -- the episode; no foreign key (retention may prune it)
  origin        TEXT NOT NULL,           -- CHOSEN (asked for, or kept) | AUTO
  state         TEXT NOT NULL,           -- QUEUED | DONE | FAILED
  mobile_ok     INTEGER NOT NULL,        -- "Download now on mobile data"
  requested_at, completed_at, bytes, path,
  PRIMARY KEY (show_id, guid)
);

-- ===== Local only: sync machinery =====

CREATE TABLE device (
  id           TEXT PRIMARY KEY,         -- generated on first launch
  last_hlc     INTEGER NOT NULL,         -- highest HLC issued or seen
  pull_cursor  INTEGER NOT NULL DEFAULT 0  -- highest server_seq pulled
);

CREATE TABLE outbox (
  seq      INTEGER PRIMARY KEY AUTOINCREMENT,  -- local order only
  kind     TEXT NOT NULL,              -- e.g. episode_position, listen_stats, show, category
  payload  TEXT NOT NULL,              -- JSON, including its original hlc
  hlc      INTEGER NOT NULL
);
```

**Derived values** (computed, never synced)

- **duration(episode)** = `episode_meta.duration_ms` (player-reported) when present, otherwise the local `episode.duration_ms`, otherwise unknown.
- **counts\_as\_listened(episode)** = finished (`played_by = FINISHED`), **or** the current position is at or past the threshold: 30% of `duration` when it's known, otherwise 10 minutes. The rule follows the current position. Skimming through to hear one story counts once you're past the line, scrubbing back below it undoes it, and marking the episode unplayed (which resets the position to 0) clears it.
- **listened\_at(episode)** = the later of `episode_played.hlc` (only if `played_by = FINISHED`) and `episode_position.hlc` (if past the threshold), and undefined when the episode doesn't count.
- **played\_at(episode)** = the later of `episode_played.hlc` (only if `played_by = FINISHED`) and `episode_position.hlc` (whenever the position is past 0): when it was last played at all, however briefly. This, not listened\_at, is what "Last played …" says for a show or category, and what the Shows list's Recently played and Least recently played sort by. Ordering in the rotation (Up Next, the Categories list, a category's queue) stays on listened\_at, so sampling a few minutes doesn't send a show or category to the back, but the words never claim "Not played yet" about something you've played.
- **lastListened(category)** = `MAX(listened_at)` over episodes in that category's subscribed shows. **lastListened(show)** works the same way for a single show.
- **In progress** = `position_ms > 0`, and either not played or the position's `hlc` is newer than the played `hlc` (a re-listen of a played episode, which stays played and out of the queues). In addition, either the show is serial or the position's `hlc` falls within the in-progress expiry window (default 6 months, user-configurable). Expiry is derived, never written, so nothing syncs and resuming the episode from Played brings it straight back.
- **Played** (screen) = every episode with a position or played row, joined to `episode_meta`, ordered by the later of its position and played `hlc`, newest first. One entry per episode, at its most recent activity. There's no listen log.

**Listening stats** are sums of `listen_stats` across devices. They're recorded from v1, but there's no stats screen yet.

**Artwork.** Show art comes from the channel-level `itunes:image href`, with RSS `<image><url>` as a fallback. Episode art comes from the item-level `itunes:image` and is often missing, so the UI uses `COALESCE(episode.image_url, show_feed.image_url)`. Images are cached on disk by URL through the image loader (Coil 3 is KMP), not stored in the database.

## Sync

**Planned (decided 30 Nov; reverses 28 Nov's "not for now").** Devices will sync through a server. Until it's built, each device stands alone, and OPML export and import move shows between them. The local tables already carry HLCs and an outbox for it. The server, sign-in and how sync is paid for are still to be decided; the design below is the plan so far, written with Supabase in mind.

Devices would sync through the server. Each device works from its local database and outbox, so sync can always lag or fail without losing data.

| Data | Rule |
| --- | --- |
| `episode_position`, `episode_played` | Last write wins, per row. They're separate tables so that each needs only a row-level rule |
| `episode_meta` | Last write wins, per row. The duration is only ever the player's, so there's no conflicting rule |
| `listen_stats` | Last write wins, per row. Only the owning device writes a row, so totals are sums across devices |
| `category`, `apple_category_map`, `show` | Last write wins, per record; deletes and unsubscribes are tombstones |
| Feed cache, downloads | Not synced; each device re-fetches its own |

**Write triggers.** During playback, the device writes `episode_position` and adds the time played since the last write to today's `listen_stats` row:

1. Every 30 seconds
2. On pause
3. On stop
4. On seek or scrub (time skipped doesn't count towards listening stats)

Devices that are only browsing never write playback state.

**Outbox.** Every change, online or not, is written locally with its HLC first, then queued in `outbox`. The push drains the outbox, sending each change **with the HLC recorded when it happened**, never the push time. Retries resend the same row, so pushes are idempotent. Changes made in aeroplane mode keep their real times and merge into the right place when the device reconnects.

**Pull before play.** Before resuming any episode, the device pulls the latest state. This stops a device with stale data from writing an old position 30 seconds later and having it win as the newest write.

**Hybrid logical clock.** A 64-bit value with wall-clock milliseconds in the high bits and a counter in the low bits, so plain numeric comparison orders it.

- Issue: `hlc = max(now_ms, device.last_hlc.ms)`; the counter increments when the ms part doesn't advance.
- Receive: `device.last_hlc = max(device.last_hlc, incoming)`, so later local writes order after anything this device has seen.
- Skew then only affects truly concurrent writes, where neither device had seen the other's write.

**Backend: Supabase** (Postgres and Auth). Pro costs $25/month.

- **Push.** The outbox drains to Postgres, and the server does the merging. Last-write-wins rows use `INSERT … ON CONFLICT … DO UPDATE … WHERE excluded.hlc > existing.hlc`. Postgres applies that `WHERE` to the whole row, which is why position and played state are separate tables. A losing write updates nothing, so it never bumps `server_seq`.
- **Pull.** Every server row also carries `server_seq`, a bigserial assigned on write. Devices pull `WHERE server_seq > device.pull_cursor`. **The HLC decides which write wins; `server_seq` decides what's new.** An HLC cursor would miss writes that arrive late carrying old timestamps, such as a phone coming out of aeroplane mode.
- **Daily background sync** (once sync ships). A WorkManager job that keeps idle devices fresh and stops Supabase pausing the free project for inactivity. If the project does pause, sync just waits; nothing is lost.

**Duplicate shows are the server's job.** Two devices can subscribe to the same feed through different URLs before they sync (an old URL that later redirects, and the new one), or two feeds can share a `podcast:guid`. Spotting and merging those is for the sync server; the app never reconciles shows between devices.

**Auth (with sync only).** The app has no account without sync. Social sign-in only: Google on Android, Automotive OS and desktop, and Sign in with Apple on iOS (required alongside Google). There's no email/password and no magic links, so no SMTP is needed. Phones get the native account picker through supabase-kt Compose Auth; desktop uses supabase-kt's localhost callback. Every server table has `user_id UUID NOT NULL DEFAULT auth.uid()` with the row-level security policy `user_id = auth.uid()`, so the publishable key can ship in the app.

## Search

Discover searches **Apple's podcast directory**, straight from the device: no key, no account, nothing of ours in between. It's for discovery only: once you've subscribed, everything comes from the show's own feed.

- **Request.** `GET https://itunes.apple.com/search?media=podcast&entity=podcast&term=<query>&country=<device region>&limit=200`, plus `explicit=No` when "Hide explicit" is on. The query is 1–100 characters after trimming.
- **When.** After a short pause in typing and on submit, never per keystroke. Apple documents a limit of roughly 20 calls a minute (per IP, so per user, not per app). A refusal (403 or 429) says search is busy, with Try again; no connection says it can't reach the directory (your shows still play), with Try again; no results suggests fewer words or the show's exact name.
- **Loading.** A first search shows placeholder rows; refining keeps the previous results, dimmed, under a thin bar until the new ones arrive.
- **What's used from a result.** Apple's ID, title, author, artwork (the 600 px URL, else the 100 px one), feed URL, genre IDs (Apple’s field name) and explicitness. Results without a feed URL are dropped: they can't be subscribed to.
- **Results** show artwork, name and host, in Apple's order. A show you already subscribe to (matched by normalised feed URL) says Subscribed.
- **Tapping a show** opens its page at once. For one you don't have, the page shows a spinner while its feed is read and stored *unsubscribed* (a show's ID comes from its feed URL, so the page can open first), then you can play episodes before deciding; its Subscribe button subscribes. If the feed can't be read, the page says why. Unsubscribed shows stay out of the rotation, In Progress and feed refresh.
- **Subscribe** (on a result) reads the feed (a spinner in place of the button) and subscribes straight away, with no category sheet: the category comes from Apple's category for the show (a subcategory such as Daily News through its parent, News) via `apple_category_map`, else the feed's own category. Change it on the show's page. If the feed can't be read, the row says why and nothing is subscribed. Nothing from Apple is stored: everything the app keeps about a show comes from its own feed.
- **Privacy.** Apple sees the search text and the device's IP address; the privacy policy says so. Private feed URLs are never sent anywhere but their own host.
- **Single directory.** Apple's directory only (see Compliance › UK Online Safety Act). Adding a second source, such as fyyd or Podcast Index, needs a legal review first.
- **Apple's terms** describe the Search API as being for promoting Apple's stores. Many podcast apps (AntennaPod among them) use it this way. If Apple objects, we switch source or shut the app down (decided 28 Nov).

**Hide explicit.** A plain preference in Settings, off by default, not a safety feature: the app is 18+. It filters search results on the show's explicitness and hides episodes flagged explicit in their feed.

## Architecture

All logic lives in a shared KMP module. Each platform app supplies only audio playback and the shell around the shared Compose Multiplatform UI.

&#91;embedded content: architecture · shared module + 3 platform apps\]

Each platform implements the Player API and reports position back to the shared module, which writes the play events. Once you've subscribed, episodes come straight from each show's RSS feed; Apple's directory is used only for discovery.

**Repository layout.**

| Path | Contains |
| --- | --- |
| `shared/core`, `shared/presentation`, `shared/ui` | The app's shared code: rules and data, ViewModels, Compose screens |

The search backend that was built and then dropped (28 Nov) is kept on the `backend` branch and the `backend-archive` tag.

**Thin UI rule.** Every screen's state and logic lives in a shared ViewModel in `commonMain`. That's the AndroidX KMP `ViewModel`, exposing a `StateFlow<UiState>` and taking intents. Composables only render state and forward intents.

- No queue rules, formatting or validation inside composables.
- Navigation state (which screen, which arguments) is shared. Each UI renders it its own way.
- String and image resources are reachable from Swift (for example through moko-resources), or are accepted as a later duplication cost.
- Swift consumes shared code through SKIE or KMP-NativeCoroutines.

This keeps iOS free to replace any Compose screen with SwiftUI, one screen at a time, by hosting each in the other (`ComposeUIViewController` / `UIKitView`).

**Desktop playback**

- **Decoding: FFmpeg through JavaCV.** Use an LGPL FFmpeg build, shipped as per-platform native jars (not `javacv-platform`), with PCM output through `javax.sound`. `atempo` gives pitch-corrected speed, and `silenceremove` makes skip-silence possible later. It plays every format, including Ogg, Opus and FLAC. The playback loop (frame pull, filter graph, PCM out, seek, pause, buffering) is ours to write.
- **Networking: a loopback proxy over OkHttp.** It handles redirects, premium credentials, signed-URL retry, `Range` passthrough for seeking, and streaming to disk.
- **Proxy security.** Bind to `127.0.0.1` only, on a random port, with an unguessable per-session token in every path. Allow `GET` and `HEAD` only, and only for episodes the app asked to play. Start it lazily and stop it when idle.
- **OS media controls: Nucleus Media Control**, which covers MPRIS on Linux, SMTC on Windows and MPNowPlayingInfoCenter on macOS. JMTC is the fallback if it proves immature.
- **Rejected:**
  - vlcj: GPL licence, and VLC has to be bundled per OS.
  - JavaFX Media: no pitch correction, and no rate change at all on streams of unknown length.
  - Native players: three implementations, each with different format gaps.

**Packaging.** jpackage, with a jlink-trimmed runtime and AppCDS for faster startup. GraalVM native-image is deferred: the stack is heavy on JNI (Skiko, JavaCV, Nucleus, SQLite), AWT support on macOS is incomplete, and the Graal Gradle plugin doesn't work with the Kotlin Multiplatform plugin. To keep that door open, prefer libraries that don't rely on reflection, such as kotlinx.serialization over Gson or Jackson.

## Storage

There are two kinds of saved audio. A **download** stays until you delete it or an auto-delete rule removes it. A **temporary copy** is what's left after streaming an episode in full: the system can clear it at any time, and **Keep** turns it into a download at once, with no network. Nothing else downloads in the background. Apart from downloads, the footprint is disposable cache that the OS can reclaim.

| Kind | Location (Android) | Limit |
| --- | --- | --- |
| Downloads (yours, and auto download's) | `getExternalFilesDir()/downloads`: app-specific, never the shared Music or Downloads folders, removed on uninstall | Auto download stops at its own limit; downloads you ask for can go past it |
| Streaming cache: what you've streamed, so seeking back or listening again doesn't fetch it twice. An episode that's in it whole is a temporary copy | `cacheDir`: the OS may delete it, and "Clear cache" wipes it | `min(getCacheQuotaBytes(), 5% of free space)`, least recently used evicted first |
| Artwork | `cacheDir`, Coil disk cache | `maxSizePercent(0.02)`, clamped to 10–250 MB |

**Playback always prefers the local copy:** a download's file, else the streaming cache, else the network.

**Dynamic ad insertion.** Ad slots sit at fixed points in the content, but the ads that fill them vary in length with every fetch, so two devices' copies can be offset from each other by up to a couple of minutes. Nothing can line them up exactly. When resuming a position saved on a copy whose length differs from the local one by more than 5 seconds (`duration_at_save_ms`), rewind 30 seconds. The local length is the player's, checked once it has opened the copy; the feed's stated length is never used for this, as it rarely matches any copy. That way you sometimes hear a little again, but never skip anything.

Design: the "Downloads and offline" row on the design canvas, and the brief beside it.

### Downloading

- **One episode:** a download button on the episode's screen (the player), level with the show's name, with its state on a line under the name ("Downloading · 42% of 64 MB", "Waiting for Wi-Fi · 64 MB", "Temporary copy · may be cleared", "Downloaded · 64 MB", "Download failed"). Its states: an outlined download (not downloaded); a ring round a stop while downloading (tap to cancel); an hourglass while waiting (for Wi-Fi: tap to download on mobile data now); a labelled **Keep** for a temporary copy; a filled tick once downloaded (tap for a menu with **Delete download**, in the error colour: the same words, and the same Undo, as the Downloads list); retry after a failure. An episode whose only enclosure is a video can't be downloaded and has no button. The episode's screen is Now Playing, so this one button serves both.
- **Download episodes** (a download button labelled "Download episodes…" beside the list's heading, on Up Next, a genre's queue and a subscribed show's Episodes): a selection mode. In Progress and the page header step aside while it's on, so only the list being counted shows; Back or the close button leaves it. Rows get checkboxes and a tap ticks them; play buttons stay and keep their meaning. Its controls sit together in one sheet docked under the list (not modal: the list above stays tappable): the title and close button, then how to pick, "Episodes | Hours | I’ll choose". Episodes and Hours show "Next [− _n_ +] episodes" (or hours), which ticks the first _n_ (or the first _n_ hours' worth) as it changes, counting only the episodes still to hear that are already loaded in the list (a played one can be ticked by hand): it never fetches more, and scrolling to load more raises its cap. I’ll choose hides the stepper and keeps what's ticked; you tick rows yourself. Tapping a row while counting switches to I’ll choose, so the stepper never shows a number that no longer matches the ticks. Under that, the estimated size against the phone's free space ("4 to download · ≈ 1.1 GB of 6.4 GB free"): the phone's space, as downloads you choose don't count against auto download's limit. Episodes already downloaded show a greyed download-done mark in place of the checkbox and can't be ticked. "Download 4 episodes" confirms, and the mode ends.
- **Auto download** (Download settings, **off until switched on**): keeps the first _a_ episodes of Up Next downloaded (default 5), up to _b_ (default 1 GB), whichever comes first. Episodes it fetched that slip back in Up Next are kept. For an episodic show, a newer auto download replaces the show's older unplayed one; serial shows are left alone. When the limit is full, the auto download furthest back in Up Next makes room, episodic before serial. Downloads you asked for or kept don't count and are never removed by these rules. Wi-Fi only, unless "Also on mobile data" is on; with Data Saver (Android) or Low Data Mode (iOS) on, it never uses mobile data. Switching it off cancels what it hasn't fetched; what it has stays until auto delete.
- **Sizes** come from the feed's enclosure `length`, else the episode's length at 128 kbit/s.
- **Networks.** The app tells apart Wi-Fi (or a cable; a phone's hotspot counts as Wi-Fi), mobile data, and mobile data while roaming. On Wi-Fi, downloads just run. On mobile data, asking for a download first asks: "You're on mobile data · This episode is about 64 MB", with **Download now on mobile data** and **Wait for Wi-Fi**, and a **Don't ask again** checkbox. Dismissing it counts as Wait for Wi-Fi. Confirming with Don't ask again ticked turns off "Ask before using mobile data" and says so in a snackbar ("We won't ask about mobile data again. You can turn it back on in Download settings.") with **Undo**, which turns it back on, pauses that download (waiting for Wi-Fi) and asks again with the box unticked. A download you sent over mobile data carries on; one started on Wi-Fi pauses and carries on when Wi-Fi returns.
- **Roaming:** "Allow downloads when roaming", off by default. While it's off nothing downloads when roaming, and downloads you ask for wait for Wi-Fi (without asking). When it's on, roaming behaves like mobile data.
- **Storage full:** when the phone is nearly full, downloads pause, their rows say Waiting for space, and a banner says "Storage full. Downloads are paused." with **Manage** (the Downloads list). Downloads are never deleted for space.
- **Interrupted:** Android limits long background transfers. If it stops downloads, they carry on from where they stopped (HTTP range requests). *Not built yet:* a notification saying "Downloads paused. Tap to resume". Downloads you asked for go before auto downloads.
- **Checked, not trusted:** a download counts as done only when the server sent audio (a 2xx answer with something in it); a redirect it couldn't follow, or an empty answer, is a failed download, with retry. Redirects are followed even from `https` to `http` (podcast trackers often hand off to `http`, and each hop is tried over `https` first anyway). A download that says it's done but whose file is gone or empty goes back in the queue at the next sweep.
- **Expiring links:** see Premium feeds › Signed audio links.
- Video is never downloaded (see playback.md › Video): a video episode's audio can be.
- **Per device:** downloads don't sync. Desktop has them under the same rules, minus mobile data.

### Row states

One 16dp icon in the row's meta line, after the length and after the video badge. Its shape carries the meaning, never colour alone; only Downloaded is teal.

| State | Icon | Meaning |
| --- | --- | --- |
| Not downloaded | none | Streams when played |
| Temporary copy | clock (`history_toggle_off`) | Streamed in full; may be cleared. Plays offline |
| Queued, waiting for Wi-Fi, waiting for space | hourglass | One look; the episode screen and the Downloads list say which |
| Downloading | a small progress ring | |
| Downloaded | filled `download_done`, teal | Plays offline |
| Failed | `sync_problem` | The episode screen retries |
| Can't download (video only) | none | No download button either |

### Deleting

- **Auto delete** (Download settings) applies to every download, yours and auto download's, by two rules, each a picker that starts with **Never**:
  - **After playing:** _c_ days after the episode is played (Never, 1, 3 or 7 days; default 1). Played means finished or marked played, here or on another device (played state syncs, so finishing elsewhere starts the clock here too). Finished is already late (stopped with 2 minutes or less left), so the 30% "counts as listened" line plays no part. An episode downloaded or kept after it was played counts from the download instead, so keeping one you've heard doesn't lose it at the next sweep.
  - **If never played:** _d_ after it was downloaded (Never, 1 week, 1 month, 3 months, 6 months, 1 year; default 6 months).
- **Retention, unsubscribing and In Progress expiry also remove auto downloads.** A download you asked for or kept survives them (see Retention and show type).
- **App start and every sweep:** files are reconciled against the database, and strays left by crashes or killed downloads are deleted, as are downloads whose episode has gone.
- Automotive OS uses smaller defaults.

### The Downloads list

Settings › Downloads, and the storage-full banner's Manage. For managing storage, so its rows have no play buttons; tapping one opens the episode.

- **A storage card** measures auto download's allowance, not the phone: "Auto downloads · 640 MB of 1 GB", a bar, and a line for what's outside it ("Plus 580 MB you chose, and 220 MB of temporary copies. 6.4 GB free on this phone."). **Change limit** opens Download settings. Once auto download has fetched something, a clear sits beside it (error colour), and it asks first. While auto download is on it's **Turn off and clear**: "Turn off auto download?" "This frees 307 MB from 5 episodes. Damask remembers how far you got in each one, so you can carry on where you left off whenever you're online. Auto download stays off until you turn it back on in Download settings." (Clearing alone would be undone at the next sweep, which fetches the same episodes again.) With auto download already off it's **Clear**: "Delete auto downloads?" Downloads you chose are never touched.
- **In progress:** what's downloading or waiting, with the reason, and a cancel on each row.
- **Downloaded:** newest first, a delete (bin, neutral colour) on each row: instant, with an Undo snackbar. **Delete all** (error colour) beside the heading deletes every download, yours and auto download's, and cancels any on their way, after asking: "Delete all downloads?" "This frees 1.4 GB from 23 episodes. Damask remembers how far you got in each one…" Auto download stays as it is.
- **Temporary copies:** "Left over from streaming. Your phone may clear these." Keep on each row, and Clear all for the section.

### Download settings

Settings › Downloads › Download settings (the tune icon on the Downloads list).

- **Auto download:** Keep Up Next downloaded (off), Episodes (5), Up to (1 GB), Also on mobile data (off).
- **Auto delete:** After playing (1 day after you finish), If never played (6 months after downloading).
- **Networks:** Ask before using mobile data (on), Allow downloads when roaming (off).
- **Offline:** Hide episodes that can't play (off).

### Offline

- **What can play offline:** a download, or a temporary copy.
- **Everything else is dimmed** (the whole row at 38% opacity) in every list while offline, and its play button is off. "Hide episodes that can't play" hides them instead.
- **Autoplay skips** to the next episode in its context that can play, rather than stopping on one that can't.
- **A banner** says "You're offline. Downloaded episodes still play." There's one banner slot: offline outranks storage full, which can't matter until you're back online.

### Polite background work

- Downloads run while the app is open, and in a data sync foreground service (a quiet "Downloading episodes" notification) while it's in the background. If Android won't start the service (the app's already in the background), downloads carry on while the process lives and resume next time. Auto download and auto delete run when the app starts, ten seconds after the library or network settles, and every six hours while it runs. *Not built yet:* a periodic background worker for when the app hasn't been opened in a while.
- Feeds are checked for new episodes when the app opens, if the last check is over an hour old, and hourly while it runs, never while offline; pulling down on Home, Check now, or on desktop Library › Check for new episodes (⌘R on a Mac, Ctrl+R elsewhere), checks at once. One check runs at a time.
- Feed refreshes use conditional GETs (`ETag` / `If-Modified-Since`).
- Media and caches are excluded from Android Auto Backup.

## Premium feeds

Premium shows arrive as private RSS feeds: a per-subscriber URL with a token in it, as issued by Patreon, Supercast, Supporting Cast, Memberful and similar hosts. They're supported in v1. Subscriptions locked to a platform (Apple Podcasts Subscriptions, Spotify, Wondery+) expose no feed and can't be supported.

- **Add by URL.** "Add a feed by URL" at the top of Discover (and on its no-results and offline states) opens its own screen: paste a link, Add (or Go on the keyboard). Search can't find private feeds, and the same flow covers public feeds missing from the directory. It forgives what people paste (spaces, no `https://`, `feed://`, `podcast://`, `itpc://`, `pcast://`) and keeps the query string, where private tokens live. The feed is read ("Checking the feed…") and the show opens as a preview to listen first, like a Discover result; one you already have opens in Shows. Not a link, needs a login, or unreadable: the dialog says so.
- **The URL is a secret.** It's never sent to search, it's masked in the UI, and it's kept out of logs and crash reports. It stays on the device.
- **Basic-auth feeds.** Credentials go in the Android Keystore or iOS Keychain, never in the database.
- **Replace feed URL.** An action on the show for when a host issues a new URL. The show keeps its ID, category, settings and history. Redirects and `itunes:new-feed-url` take the same path automatically.
- **A premium feed is its own show.** There's no linking or matching between feeds. Shows and episodes can't be matched reliably across feeds: GUIDs, titles, artwork and timings all differ. If you switch to an ad-free feed, you unsubscribe from the public one yourself. Played state doesn't carry over.
- **Lapsed or revoked feeds.** A 401 or 403 marks the show "feed unavailable" with a prompt to replace the URL. Episodes already downloaded stay playable, and nothing gets deleted.
- **Signed audio links.** Some hosts' enclosure URLs expire. A download that gets a 403 triggers a feed re-fetch for fresh links before it's reported as a failure.
- **Pocket Casts import.** Its OPML export includes private feed URLs (checked on a real export with an Acast premium feed), so premium shows come across with the import.

## Compliance

As designed, the app is outside the UK Online Safety Act, and it's for over-18s only. This is a conservative reading, not legal advice; a solicitor reviews it if the app does well.

**UK Online Safety Act: stay out of scope**

- **Search a single directory only:** Apple's podcast directory. Searching more than one website or database makes the app a regulated search service. Adding fyyd, Podcast Index or any other second directory would cross that line.
- **No user-to-user features without a review first.** That means no shared playlists, comments, public profiles or anything else users publish for one another.
- The app publishes no content of its own, so the pornography duties don't apply.

**18+ only, everywhere**

The catalogue has nothing reliable for age-limiting search results, so the app is for adults. Per-country ages of majority may come later; the rules differ by country, so for now it's one rating.

- Store listings are rated 18+.
- On mobile, query the Play Age Signals API (Android) or Apple's Declared Age Range API (iOS) on each launch. A minor signal shows a blocking "Damask is for over-18s" screen.
- There is no in-app self-declaration: an unknown signal doesn't block anything.
- Desktop and other non-store builds have no store signal and rely on the terms of service.
- Launch in the UK only at first.
- Store the age **band** only (`18+`, `13–17`, `under-13`, `unknown`), never a birthdate, on the device. `unknown` counts as no information, so it never overrides a known band. There's no account, so a block applies to that device, and lifts when the store's signal changes.
- "Hide explicit" is a plain preference, not part of the age gate (see Search).

**Mapping signals to bands.** Check the signal's status before its bounds, because the two APIs read null differently:

- **Apple:** a `nil` lower bound means the user is below the lowest age gate, so the band is minor.
- **Google:** a `null` lower bound together with a not-shared or verification-required status means no signal, so the band is `unknown`, not minor.

Each platform's mapping gets its own tests.

## Pricing

**Free.** No account, no ads, no in-app purchases (decided 28 Nov: it isn't going to make money, so it's built to cost nothing). The only costs are the stores' developer fees (Google Play's one-off fee; the Apple Developer Program for iOS) and a domain. Sync (planned, see Sync) is the one part with an ongoing cost; how it's paid for is still to be decided.

## Licences

Every library is under a permissive licence or the LGPL; nothing is GPL. The one exception is Google's Cast SDK on Android (below).

| Component | Licence | Notes |
| --- | --- | --- |
| Nucleus Media Control | MIT | Use `dev.nucleusframework:nucleus.media-control`, the current group ID |
| FFmpeg through JavaCV | FFmpeg LGPL 2.1+; JavaCV Apache 2.0 | Depend on `org.bytedeco:ffmpeg`, never the `-gpl` artifacts |
| JMTC (fallback) | MIT | Pre-1.0, and no macOS support |
| Kotlin, Compose Multiplatform, AndroidX (Media3, WorkManager, ViewModel), SQLDelight, Ktor, OkHttp, Coil, kotlinx.serialization, xmlutil, Okio, moko-resources, SKIE | Apache 2.0 |  |
| KMP-NativeCoroutines | MIT |  |
| sqlite-jdbc | Apache 2.0 (SQLite: public domain) |  |
| Google Cast SDK (`play-services-cast-framework` and the Play services it needs), Android only | Android SDK terms (closed source) | The one exception to the rule above, for Chromecast (decided 30 Nov). Allowed in Licensee artifact by artifact and version by version, so an upgrade is a reviewed change |

**In the app.** Settings › About › Open-source licences lists every library the build ships, with its version and licence; tapping one opens its licence (or its source, where the POM gives no licence link). The list is Licensee's own report from the build, the same one `check` validates, so it can't drift from what ships: bundled as an Android asset (`bundleAndroidAsset`) and copied into the desktop app's resources. iOS shows "No licence list here" until its app exists. Decided 1 Dec: Licensee's report rather than Google's oss-licenses plugin, which is Android-only and adds another Play services artifact.

**FFmpeg's LGPL obligations**

- Ship it as separate dynamic libraries, as JavaCPP does by default.
- Include the LGPL text, and link to the exact FFmpeg source of the build you ship.
- Don't prevent users from replacing the libraries.
- Never use FFmpeg in the iOS App Store build, because of the long-disputed LGPL and App Store compatibility. iOS stays on AVPlayer.

**Patents.** MP3 patents have expired. FFmpeg's own AAC decoder on desktop isn't covered by a patent licence, whereas the OS decoders on Android, iOS, macOS and Windows are.  Where the build supports it, prefer FFmpeg's wrappers around the OS's own licensed decoders: `aac_at` (AudioToolbox) on macOS and `aac_mf` (Media Foundation) on Windows. Check during the desktop spike whether bytedeco's builds include them. Linux uses FFmpeg's own decoder; that risk is accepted.

**Apple's directory.** Search calls Apple's Search API from the device (see Search). Podcast Index isn't used: its terms (v2.0) forbid API credentials in client code, and running our own index of its dump needs a server, which the app no longer has.

## Decisions

Questions that came up while the spec was being written, with how each was settled.

- **"Not now" on Up Next.** Decided for v1: there is no "Not now" or snooze. Dismissing an episode means swiping to Mark played on Up Next and category queue rows (played\_by = MARKED). The episode leaves every queue, the category keeps its place and offers its next episode, and the rotation isn't affected. It can be undone from Played. Snooze ("bring it back later") can be added later if real use shows it's wanted.
- **Definition of "finished".** Decided: the true end, or stopping with 2 minutes or less left (see Finishing and autoplay). Multi-part stories inside episodic shows aren't detected, because no feed tag marks them. A show can be switched to oldest-first by hand.
- **Unknown duration.** The player's duration replaces the feed's \`itunes:duration\` as soon as the media is prepared. Unknown durations use a 10-minute threshold (see Derived values). Dynamic ad insertion is handled by keeping one copy per device and rewinding when the copies don't match (see Storage).
- **Category list.** Decided: categories are user-created, and Apple's categories act as overridable defaults through the mapping table.
- **Search.** Decided (28 Nov): Apple's podcast directory, called from the device (see Search). It replaced our own Meilisearch index of the Podcast Index dump behind a Ktor gateway, which was built but would have cost money to run; it's kept on the `backend` branch.
- **Age rating.** Decided (Nov 2026): 18+ only, everywhere, launching in the UK first (see Compliance). No in-app self-declaration screen (removed 27 Nov).
- **Sync.** Decided (30 Nov): planned, through a server; reverses 28 Nov's "not for now". The server, sign-in and cost are still open; Supabase with social sign-in only is the plan so far (see Sync). Drive, Firebase and gpodder were considered and rejected.
- **iOS UI.** Decided: Compose Multiplatform first. The thin UI rule (see Architecture) lets screens move to SwiftUI one at a time later. CarPlay, the audio session and Now Playing are native Swift either way.
- **Colour and Material You.** Decided: Material You is supported as a user option, Settings › Appearance › "Use wallpaper colours", off by default (the Damask brand scheme is the default; changed 27 Nov) and hidden where the platform lacks it. Everywhere else, and for users who turn it off, the app uses a Default brand scheme `(teal #0f766e primary, indigo tertiary; no red, orange or amber in the brand, since those read as danger)` with light and dark variants. UI code reads Material 3 colour roles only (`MaterialTheme.colorScheme`), never hex values, so the scheme can be swapped at runtime. The roles and both schemes are in the [design system](https://claude.ai/artifact/EZHMHvdS5nqQch8gN5a4SK).
- **Summarised values.** Decided: any relative or rounded value ("3 weeks ago", "32 min left", a percentage, a rounded count) must show the exact value on long press (touch) or hover/focus (desktop), and expose it as the accessible label. No summary ships without it.
- **Fonts.** Decided: platform default fonts only (`FontFamily.Default`: Roboto or the OEM font on Android, San Francisco on Apple platforms, Segoe UI on Windows). No bundled typeface.
- **Tablets and window sizes.** Decided: v1 supports all three Material window size classes. Compact (phones, under 600dp): bottom navigation bar, one pane. Medium (600–839dp): navigation rail, one wider pane. Expanded (840dp and up, which covers landscape tablets, unfolded foldables and desktop): rail plus two panes. Home is In Progress and Up Next beside Now Playing, Categories is the list beside the selected queue, Played is the list beside the episode. Built with `NavigationSuiteScaffold` and `ListDetailPaneScaffold` from Material 3 adaptive. Check early that the Compose Multiplatform port covers desktop; if it doesn't, branch on window size class by hand.
- **Name.** Decided: the app is called **Damask**, after the figured linen Belfast was famous for. The developer name is **Linenopolis**. Rejected: Mint (Mint Pod, an existing iOS podcast app), Linen ("Linen: Daily Devotion & Prayer" holds `com.linen.app` on Play, and "Linen Prayer" vs "Linen Player" is one letter apart), Flax (a friend's company, Flax & Teal), Weave (very crowded). Known near-miss: a small Linux wallpaper app called Damask on Flathub, so use a distinguishing store title there. Still to do: UK IPO and USPTO trademark search (classes 9 and 41), domain, Play package name, logo.
- **Now Playing artwork size.** Decided: the artwork takes whatever space is left after the controls and the show notes peek, which always keep their spacing. It shrinks on small phones rather than squeezing anything else. Feeds give large square originals (Apple requires 1400–3000 px), not thumbnails. So download each image once, then decode and cache it downsampled on device (for example a \~256 px copy for rows and the mini-player, and \~1024 px for Now Playing), never displaying the original.

## Desktop spike

The open work before desktop playback is considered de-risked:

- [x] FFmpeg through JavaCV: stream an MP3 and an Opus file through `atempo` at 2× with pitch preserved, output through `javax.sound`, with accurate seeking and pause/resume. (Done; see [Playback](playback.md) › Desktop. The `aac_at`/`aac_mf` OS decoder question is still open.)
- [ ] Loopback proxy: OkHttp, redirects (including HTTP to HTTPS), `Range` passthrough, basic auth, token-guarded paths, streaming to disk.
- [ ] Nucleus Media Control: media keys and Now Playing working on macOS, Windows and Linux. Check maintenance and licence. (Wired up with 2.5.18, MIT, on all three; the native library loads on macOS arm64. Still to confirm by hand on each OS.)
- [ ] Packaging: jpackage with a jlink-trimmed runtime and AppCDS, with the per-platform JavaCV natives and Nucleus bundled. macOS signing and notarisation of the native libraries.
