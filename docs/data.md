# Data

SQLite through SQLDelight 2, in `shared/core`. The schema follows the spec's *Data model*.

## Where things are

| Path | Contains |
|---|---|
| `shared/core/src/commonMain/sqldelight/.../db/*.sq` | The current schema and its queries, one file per table group |
| `shared/core/src/commonMain/sqldelight/migrations/<n>.sqm` | Migration from schema *n* to *n + 1* |
| `shared/core/src/commonMain/sqldelight/databases/<n>.db` | Snapshot of every released schema, used to verify migrations |
| `core/data/` | Kotlin on top: driver factories, `LibraryRepository`, `ListeningRepository`, `FeedRepository`, `CategoryPrefill`, `DeviceClock` |

The SQL dialect is SQLite 3.30: Android 12 (minSdk 31) ships SQLite 3.32, so nothing newer may be used.

Database file: `damask.db`. Android and iOS use the platform default location. Desktop uses `~/Library/Application Support/Damask` (macOS), `%APPDATA%\Damask` (Windows) or `$XDG_DATA_HOME/damask`, defaulting to `~/.local/share/damask` (Linux).

## Tables

| Synced (user state) | Local only |
|---|---|
| `category`, `apple_category_map`, `show` | `show_feed`, `show_feed_category`, `episode` (the feed cache) |
| `episode_meta`, `episode_position`, `episode_played` | `feed_fetch_state` (HTTP cache headers, feed health) |
| `listen_stats` | `device`, `outbox` (sync machinery) |

Nothing syncs yet: sync is planned but not built (spec › Sync), and nothing writes to `outbox` until it lands.

## Last write wins

Every synced row carries an `hlc`. Each synced table's `upsert` only replaces a row when the incoming `hlc` is newer:

```sql
INSERT ... ON CONFLICT (...) DO UPDATE SET ... WHERE excluded.hlc > episode_position.hlc;
```

That is the same rule the sync server will use (spec › Sync), so pulled changes merge locally the same way. Position and played state are separate tables so each needs only a row-level rule. The exception is `listen_stats.addLocal`, which adds this device's time to its own row. Only the owning device writes a row.

## HLC timestamps

`Hlc` packs wall-clock milliseconds into the high bits and a 16-bit counter into the low bits, so plain numeric comparison orders them. `DeviceClock` owns the device's `HlcClock` and persists `device.last_hlc` after every issue, so timestamps keep increasing across restarts even if the wall clock goes backwards. `receive()` is for HLCs pulled from the server.

## Seeded rows have fixed IDs

Rows every device creates for itself must have the same ID everywhere, or sync would duplicate them:

- Uncategorised: `uncategorised` (seeded by the schema).
- Apple's top-level categories: `apple:<name>`, e.g. `apple:healthandfitness` (seeded at import by `CategoryPrefill`).

Seeded rows use HLC 0, so any user rename, merge or delete wins over them.

## Reading: `LibraryRepository`

`load()` builds the rotation's `Library`; `observe()` loads it again whenever a table it reads changes (`AppGraph.library`), and `observeLastChecked()` gives Home's "Checked …". Presentation never queries the database itself: it watches these flows (and `DownloadRepository.observeAll()`). It reads every feed-cache episode, plus episodes that have left their feed but still have `episode_meta` (so Played survives pruning).

## Writing user state: `ListeningRepository`

`savePosition`, `markPlayed`, `markUnplayed` (also resets the position to 0) and `reportPlayerDuration`. `recordListening` is a playback write trigger: the position, today's listening time (the day in the device's time zone) and any finish in one transaction, skipping the position once the episode was marked played while playing. Each runs in a transaction, takes a fresh HLC, and first makes sure the episode has its `episode_meta` record.

## Schema 3: preferences

`app_setting` (local only) holds this device's preferences as key/value text: "Hide explicit" and "Use wallpaper colours". `presentation/app/UserPreferencesRepository` reads and writes it.

## Schema 8: no show aliases

`migrations/7.sqm` drops `show_alias`. Duplicate shows across devices are a sync server's problem (spec › Sync), and nothing on the device ever wrote an alias.

## Schema 9: no `feed_url_norm` index

`migrations/8.sqm` drops `show_feed_url_norm`: no query on the device looks shows up by it. The column stays for the sync server, which spots duplicate shows by it.

## Schema 10: video versions

`migrations/9.sqm` adds `episode.video_url`: an episode's video version from `podcast:alternateEnclosure` (playback.md › Video). Feed cache only, never synced; null for audio-only episodes.

## Schema 11: re-read every feed once

`migrations/10.sqm` clears every feed's ETag and Last-Modified, so the next refresh fetches each feed in full. Feeds fetched before schema 10 kept being answered "not modified", so the new parser never saw their video versions. **Whenever the parser learns to read something new, add the same reset**, or existing shows won't get it until their feed happens to change.

## Schema 12: downloads

`migrations/11.sqm` adds `episode.enclosure_length` and `episode.enclosure_type` (size estimates; a `video/*` enclosure can't be downloaded) and the `download` table: one row per download on this device, never synced (spec › Storage). `episode.download_path` is no longer used; SQLite 3.32 can't drop it. Feeds are re-read in full once so the new columns fill in. `core/data/DownloadRepository` writes the table; progress is kept in memory only, so a download running doesn't reload the library on every chunk.

## Schema 13: one view of an episode with its state

`migrations/12.sqm` adds the view `feed_episode_state` (`Library.sq`): a feed-cache episode with its show's art, its download, the length the player found, its position and its played state. `selectEpisodes` (with the leftover `episode_meta` rows) and `selectFeedEpisodesForShow` both read it, so the two can't drift apart. No data changes. Any new query for episodes with their state reads the view too.

## Changing the schema

1. Edit the `.sq` files.
2. Add `migrations/<current>.sqm` with the same change. Don't use `REFERENCES` there: migrations are compiled without the main schema in scope. Foreign keys aren't enforced anyway (SQLite's default).
3. Run `./gradlew :shared:core:generateCommonMainDamaskDatabaseSchema` *on its own* to write the new `<n>.db` snapshot.
4. `./gradlew check` verifies the migration against the snapshots.
