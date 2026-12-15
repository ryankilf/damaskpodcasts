# Playback

How an episode gets from a tap to your ears, and how listening is recorded. The rules themselves (what counts as finished, what autoplays) are in [the spec](spec.md) › Finishing and autoplay and [Rotation](rotation.md).

## Layers

| Piece | Where | Does |
|---|---|---|
| `AudioEngine` | `presentation/playback` | The interface each platform implements: load, play, pause, seek, speed, clear, and events. It only plays. |
| `PlaybackController` | `presentation/playback` | What the UI calls (`play`, `togglePlayPause`, `seekTo`, `skipBy`, `setSpeed`, `markPlayed`, `skipToNext`, `stop`) and the `NowPlaying` state it shows. One per process, on `AppGraph.playback`. |
| `PlaybackCore` | `presentation/playback` | The rules: resume, save, finish, autoplay. Handles engine events whoever caused them (the app, the notification, headphones, the car). Marking played or unplayed and stopping for good, which depend on what's loaded, are its too (`PlaybackMarks.kt`). |
| `ListeningSession` | `presentation/playback` | The episode being played: saves its position and adds listening time on the write triggers. |
| `PlaybackPlan` | `presentation/playback` | Works out what to load: the audio's address (a download wins over the feed URL), the start position, the context, the category. |
| `Media3Engine` + `PlaybackService` | `androidApp/playback` | Android: ExoPlayer in a `MediaLibraryService`, driven through a `MediaController`. An episode becomes a media item, and back, in `CastMediaItems.kt` alone. |
| `CarLibrary`, `CarControls`, `CarArtworkSource` | `presentation/car` | Android Auto: what the car lists, what its buttons do, its pictures. |
| `CarSessionCallback`, `ArtworkProvider` | `androidApp/car` | Android Auto: the session as the car sees it, kept in step with the library and the speed; covers scaled for the car, at sizes the provider decides. |
| `FfmpegEngine` + `FfmpegDecoder` + `PcmSink` | `desktopApp/playback` | Desktop: FFmpeg through JavaCV, PCM out through `javax.sound`. |

iOS has no engine yet (`NoAudioEngine`), so its controls show disabled.

## What happens

- **Play.** If the episode is already loaded, it resumes. Otherwise the current episode is saved (it stays In Progress) and the new one loads at its resume point: the saved position if it's in progress, rewound 30 seconds when the copy's length changed (dynamic ad insertion, `ResumePosition`), else the start. The context comes from where it was started; resuming from In Progress uses the context saved with it.
- **Write triggers** (spec › Sync): the position is saved every 30 seconds while playing, and on pause, stop and seek. Each save adds the time listened since the last one to today's `listen_stats` row for the show's category, as wall time and audio time. Time skipped by seeking never counts. The position, the time and any finish are written in one transaction.
- **Finishing.** Pausing or stopping with 2 minutes or less left finishes the episode. Reaching the true end does too, and then autoplay picks the next episode for the context from a freshly read rotation (the cached one may predate the finish), or stops.
- **Mark played on the playing episode** leaves it playing; its place stops being saved, so it stays played. Holding the tick marks it played and plays the next episode in its queue.
- **The player's duration** replaces the feed's once the media is prepared.

## In the app

- **Tapping an episode row opens its screen; it doesn't play.** Play buttons play. The row decides the context either way, carried to the episode screen in `Destination.Episode.source`: Up Next rows play as Up Next, In Progress rows keep the context saved with them, category queue rows play as that category, a show's rows as that show, Played rows with no autoplay after. (`AppViewModel.onOpenEpisode`, `onRowPlayPause`, `PlaySource`.)
- **Row buttons** (`RowPlayButton`, design hand-off › EpisodeRow): every episode row ends in a button inside its progress ring. ▶ on an empty ring (not started), ▶ on the progress ring (resume), or a filled damask ⏸ while it's the episode playing. It plays or pauses in place, with the row's context; tapping the rest of the row opens the episode without playing it.
- **The mini-player** sits above the tabs on every screen while something is loaded: artwork, title, show, progress, play/pause. Tapping it opens the episode. It hides on that episode's own screen.
- **The episode screen** has working controls once the episode is the one loaded: play/pause (the damask play button), back 10 s, forward 30 s, speed (steps through 0.8×, 1×, 1.2×, 1.5×, 1.8×, 2×), and the position bar (tap or drag; screen readers can set it). Play on an episode that isn't loaded starts it with its saved context. Errors show under the controls.
- **Show notes** open from the peek at the bottom of the episode screen (tap it, its up arrow, or drag its handle up) and close with the down arrow by their heading, by dragging the heading down, or with back (the open sheet has no handle). Their compact player at the top has speed, back 10 s, play/pause, forward 30 s, mark played and a seekable position bar, so you can control playback while reading.

## Android

- **Background playback.** `PlaybackService` runs ExoPlayer in a media session, so it keeps playing with the app closed, and the notification, lock screen, headphones and Bluetooth control it. Swiping the app away stops the service only when nothing is playing.
- **Audio.** Speech content type, audio focus handled (pauses for calls and other apps), pauses when headphones are unplugged, pitch-preserving speed, back 10 s / forward 30 s.
- **"Playing" means playWhenReady**, the listener's intent, not "making sound". Buffering mid-episode isn't a stop, so it doesn't save or trigger the finish rule.
- **Streaming cache.** Audio streams through one `SimpleCache` in `cacheDir/audio`, at most the smaller of the OS's cache quota and 5% of free space, least recently used evicted first. Listening again or seeking back doesn't download again.
- **One network stack: the app's own.** Media3 doesn't fetch for itself: `StreamDataSource` hands every audio and video request to presentation's `AudioStreams`, which is core's `AudioFetch` on `HttpClients.audio`, the same client downloads use. So the user agent, redirects, retries and the HTTPS upgrade are decided once, in core, for streaming and downloads alike. The upgrade applies to every hop of a redirect chain, not just the first address: BBC enclosures go `https` mediaselector → `http` tracker → … → audio, and Android blocks cleartext, so a player that only upgraded the first address (as ours did) couldn't play them. An episode only offered over HTTP still fails, with a plain-English message; allowing cleartext for audio is an open question. A server that ignores a seek's range is skipped forward to the byte asked for.
- **System media controls** (the player in Quick Settings, the lock screen) show back 10 s, play/pause and forward 30 s, with the artwork and a seek bar. Headphones, cars and Bluetooth "next" and "previous" skip forward 30 s and back 10 s (`SkipsForNextAndPrevious`), since there's no next track within an episode. The rule is presentation's `onMediaKey` (`MediaKey`), which Android's `MediaKeys` player wrapper and desktop's `SystemMediaControls` both call.
- **Errors are classified by the engine and worded by the UI.** Each engine reports a `PlaybackFailure` (network, missing, insecure, other); Now Playing words it from ui's strings, so every platform says the same thing.
- **Words outside the app's screens** (the car's tabs and rows, the media-control buttons, notification channels) come from ui's `PlatformText`, which points at the screens' own strings. A platform keeps its own resource only for words no screen says.

## Chromecast

Design: the "Chromecast" row on the design canvas (Now Playing casting and connecting, the mini-player). The TV screen there (a branded receiver) isn't built: casting uses Google's default receiver for now.

- **The cast button** is on Now Playing only: in the top bar on phones, at the top of the player pane on wide layouts. It's hidden when there's nothing around to cast to (devices are looked for only while it's on screen) and on platforms without casting (desktop, iOS for now). Tapping it opens the system's device picker; while casting, the system's dialog to change or stop it.
- **While connecting**, "Connecting…" sits beside the pulsing cast icon. **While casting**, the device's name ("Living room", cut short past 160dp) sits beside the filled cast icon, in the primary colour, and the mini-player says "Playing on Living room" in place of the show.
- **Playback moves to the device** (Media3's `CastPlayer` around ExoPlayer in `PlaybackService`), and the app's rules carry on as before: positions save, finishing and autoplay work, and the notification, lock screen and car still control it. The device fetches the audio itself, over HTTPS, and the show's cover from the web (`CastMediaItems`).
- **When casting ends** (the speaker drops off, or it's stopped), the episode comes back to the phone **paused** at its place, never suddenly out loud; a snackbar says "Stopped casting. Paused at 22:06" with **Resume here** (`PausesWhenCastingEnds`, `PlaybackController.castEnded`). A connection that never completed says nothing.
- **Status** comes from the Cast SDK's sessions (`CastSessions`) through `AudioEngine.castTarget`; engines without casting never change it.
- **Not yet:** the branded receiver (the TV screen in the design); downloaded episodes, which a Chromecast can't reach on the phone (downloads aren't built yet either). Without Google Play services there's no cast button.

## Video

Video podcasts publish a video version of an episode as a Podcasting 2.0 `podcast:alternateEnclosure` beside the usual audio `enclosure`. Decided 1 Dec (the user's calls): audio first, with a Watch button; streamed only, never downloaded; a small badge on rows that have video.

- **The feed:** `VideoEnclosures` picks one video version per episode: HLS first (it adapts to the connection), else the tallest MP4 up to 1080p. Its first web `podcast:source` is the address, kept in `episode.video_url` (schema 10). Audio-only alternates (Opus and the like) are ignored.
- **Lists:** rows with video get a small video icon after their length (`EpisodeRowUi.hasVideo`).
- **Playing:** every episode starts as audio, exactly as before: downloads, the car, the lock screen and casting don't change. On any episode with video, a round toggle shows on the panel's top-right corner (a camera; headphones while watching), in the same spot over the cover or the video. It sits over the picture, so the artwork never shrinks to make room for it. Switching turns the picture over like a card (half a turn about its upright axis): the cover on the front, the video on the back. The toggle's icon crossfades alongside. The video draws in a TextureView, which can be turned in 3D; a SurfaceView can't. Tapping it on an episode that isn't playing starts it, straight onto its video; on the playing one it switches to its video stream at the same place, playing or paused as it was (`AudioEngine.watch`), and the video takes the artwork's place; tapping again goes back to audio. The toggle is on the full-screen video on its side too.
- **Controls over video look like a video player's** whatever the app's colours (`overVideo()` in `ui/theme/VideoColors.kt`): white icons and text, round buttons on translucent black, a white play button and progress. While they show, the picture dims (45% black) so they read on any video.
- **While the video shows, its controls hide.** They show for three seconds when watching starts, then fade; a tap on the video shows them again (or hides them at once). They are the watch toggle (top corner) and **full screen** (bottom corner).
- **Full screen** takes the video over the whole window, edge to edge and under the cut-out, with the status and navigation bars hidden (a swipe from the edge brings them back for a moment). Its controls hide the same way, and stay while it's paused: leave full screen (top left), the watch toggle (top right), and along the bottom the position bar and the transport row (speed, back 10, play/pause, forward 30, Played). Back or the exit button returns to Now Playing, still watching. Moving the picture between the page and full screen isn't "leaving the video": the switch back to audio waits a moment and only happens once no picture is left on screen.
- **Back to audio by itself** when the video leaves the screen (another screen, or another episode) and when the app goes to the background or the screen turns off, so video never streams unseen. A rotation doesn't count. On its side while watching, the video fills the screen.
- **Never cached:** video skips the audio's on-disk cache (`VideoStreams` routes by the item's MIME type), so it can't push episodes out of it.
- **Where:** Android only (Media3's HLS module and Compose `PlayerSurface`, through the playback session's controller). Desktop and iOS play these episodes as audio; their engines report `playsVideo = false`, so there's no Watch button.
- **Not yet:** picking a quality; casting a video to a TV deliberately (a Chromecast plays whatever's loaded, so casting while watching sends the video).

## Android Auto

Design: "Damask for Android Auto" (a doc beside the design canvas). The car draws every screen; we decide what's listed, the words and the buttons. Browse and play only.

- **Four tabs:** Up Next and In progress play directly; Categories (least recently played first) and Shows (in the order chosen on the phone) open one more list. Played episodes never appear. Every list is a list, not a grid. At most 50 rows.
- **Rows:** a title and one subtitle in the phone's summarised words ("History · Ledger & Ink", "Ledger & Ink · 32 min left", "Last played 3 days ago", "Yesterday · 47 min"); started episodes carry the progress extras so the car can draw a bar. Artwork is the show's cover from `ArtworkProvider` (`content://…artwork`), fetched once and scaled to the size the car asks for (256 px if it doesn't say, never above 1024), or the phone's initials tile drawn to a bitmap. Tabs have Material icons.
- **Playing a row** goes through the app's rules: the session hands the car's media ID (which carries its list: Up Next, In progress, a category or a show) to `PlaybackController.play`, which loads it through the app's own controller with the resume point, saving and autoplay; the car's request itself is declined, which Media3 ignores for Android Auto.
- **Buttons:** back 10 s and forward 30 s first (on a narrow screen the car shows only as many as fit), then Speed (1×, 1.2×, 1.5×, round again; its icon follows the current speed however it was changed) and Mark played. Mark played isn't on list rows: the car shows a row action as a bare icon, and a double tick on every row read as "already played". Mark played on the playing episode moves on to the next in its context first, so the car doesn't fall silent; there's no undo in the car (Played on the phone has it).
- **Next** in the car plays the next episode in the context, as autoplay would; the current one stays In progress. Headphones and Bluetooth keep "next = forward 30 s". Android Auto's controller is caught in `CarSessionCallback.onPlayerCommandRequest`; on Android Automotive the steering wheel's keys arrive as ordinary media buttons, so there every Next is the next episode (`onMediaKey` with `carSystem`, on devices with the automotive feature).
- **Colours:** the car takes its accent (the progress bar) from the app theme (`Theme.Damask`): the lighter teal `#51DBCE`, since the brand teal vanishes on a car's black screen. The buttons' look (Google's sample car player draws them dim) is the car's, not ours.
- **Lists follow the library:** when it changes (Mark played, new episodes, a position saved), every list the car has shown is marked changed and the car fetches it again, batched to at most once a second.
- **Offline covers:** a cover that fails to download is sent as the initials tile that once and not cached, so the real cover comes back with the network; only shows with no cover keep a cached tile.
- **The playing episode's cover** is the show's, through `ArtworkProvider` too, so the car, the lock screen and the notification can all read it.
- **Tried on the Android Automotive emulator** (Android 15, no Play Store; the car's own media player browses Damask the same way Android Auto does): tabs, rows, covers, Categories › a category's queue with progress, playing a row through the app's rules, Now Playing with all four buttons; Speed cycling; the steering-wheel Next; Mark played moving on and leaving the lists; the initials tile offline and the cover back online.
- **Not yet:** voice ("Hey Google, play … on Damask") waits until the rest works; resuming from the car's play button with nothing loaded; Android Automotive OS (v2). Test with Google's Desktop Head Unit (SDK Manager › SDK Tools › Android Auto Desktop Head Unit Emulator).

## Desktop

- **FFmpeg through JavaCV** (spec › Desktop playback). `FfmpegDecoder` opens the episode (URL or file), decodes to 44.1 kHz stereo 16-bit PCM, and runs it through FFmpeg's `atempo` filter when the speed isn't 1×, so speech keeps its pitch. It plays every format FFmpeg reads (MP3, AAC, Opus, Ogg, FLAC).
- **One playback thread** owns the decoder and the sound line. The UI's calls are queued to it; opening a stream happens there, so the UI never waits on the network. Writing to the sound line blocks while its buffer is full, which paces decoding to real time. The position reported is the decoded position less what's still in the output buffer (scaled by speed).
- **Networking** is FFmpeg's own for now (it sends the shared `AudioStreams.USER_AGENT`): HTTPS, redirects and reconnects work, and plain `http://` works too (desktop has no cleartext block). The spec's loopback proxy over OkHttp (download-to-disk while streaming, premium credentials, signed-URL retry) is still to come.
- **Natives:** JavaCV is used without its transitive dependencies (it would pull in OpenCV, Tesseract, JavaFX and more). Only JavaCPP and FFmpeg's LGPL build are shipped, for the OS building the app (`nativePlatform` in `desktopApp/build.gradle.kts`). There's no Windows arm64 build of FFmpeg from bytedeco; Windows on Arm would run the x64 app under emulation.
- **Tests:** `FfmpegEngineTest` decodes two 30-second test tones (MP3, Opus) to check lengths, that 2× halves the audio, seeking, and the engine's events. `RealStreamSmokeTest` is opt-in (`-Pdamask.audio=<URL>`) and streams a real episode at 1.5× from 10 minutes in.
- **OS media controls** (`SystemMediaControls`, Nucleus Media Control 2.5.18, MIT): media keys and Now Playing in Control Center on macOS, the media flyout on Windows, MPRIS on Linux. What's playing (title, show, artwork, length, position, playing or paused) is published from the controller's state; key presses come back as intents. "Next" and "previous" skip forward 30 s and back 10 s, through the same `onMediaKey` as Android.
- **Still to do:** the loopback proxy, packaging with the natives, and FFmpeg's LGPL obligations in the shipped app (licence text, a link to the exact source).
