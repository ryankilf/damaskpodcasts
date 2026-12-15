# Architecture

Damask is a Kotlin Multiplatform app. All logic is shared; each platform app supplies only its shell (and, later, audio playback).

## Modules

```mermaid
graph TD
    androidApp --> ui
    desktopApp --> ui
    iosApp["iosApp (Swift)"] -->|"Shared.framework"| ui
    ui["shared/ui<br/>Compose screens"] -->|api| presentation
    presentation["shared/presentation<br/>ViewModels, UiState"] -->|implementation| core
    core["shared/core<br/>rules, DB, feeds"]
```

| Module | Contains | May not depend on |
|---|---|---|
| `shared/core` | Domain model, rotation rules, SQLDelight database, feed fetching and parsing, import | Compose, AndroidX lifecycle, any UI toolkit, the layers above |
| `shared/presentation` | ViewModels (AndroidX KMP `ViewModel`), `UiState`, intents, navigation state | **Compose**, Android, UIKit, `shared/ui` |
| `shared/ui` | Compose Multiplatform screens, theme and design tokens | `shared/core` directly |
| `androidApp`, `desktopApp` | Entry points only | `shared/core` |
| `iosApp` | Swift entry point hosting Compose | |
| `detekt-rules` | Project lint rules (see [guardrails](guardrails.md)) | |
| `architecture-tests` | Konsist tests for the layering | |
There's no server: search calls Apple's directory from the device ([spec › Search](spec.md#search)). The search backend that was built and dropped is on the `backend` branch.

Packages follow the modules: `uk.co.kilfeder.damask.podcasts.core`, `.presentation`, `.ui`.

## Build

What the modules share is set once, in `build-logic` (an included build of convention plugins):

- `damask.kmp-library` (core, presentation, ui): the iOS, JVM and Android targets, the namespace from the module's name, SDK levels from the version catalog, and one bytecode level (`DamaskBuild`). Beyond Kotlin's default source sets it adds two groups, so code two platforms share is written once: `nonAndroidMain` (desktop and iOS, for stubs where only Android has the feature) and `jvmAndAndroidMain` (`java.io`, such as `freeBytesAt`, and the JVM test driver).
- `damask.android-app`: the app's id, SDK levels and bytecode level from the same places.
- `damask.app-identity` (the root build): the app's name and version, which are Google Play's `versionName` and `versionCode` in `gradle.properties`. Android uses both, desktop installers and the user agent use `versionName` (core generates `APP_NAME`/`APP_VERSION`; the apps read them as `AppInfo`), and `verifyAppIdentity` fails `check` when iOS's `Config.xcconfig` disagrees, since Xcode can't read Gradle. A release bumps `damask.versionCode` (Play refuses a code it has seen) and, for a visible change, `damask.versionName`.

Library versions live in `gradle/libs.versions.toml` only, the Cast SDK's pinned ones included (the licence check reads them from there). The Android app's XML themes repeat a few theme colours, which XML can't take from Compose; `AndroidColoursTest` fails when they drift.

## Why presentation has no Compose

The spec's thin UI rule says every screen's state and logic lives in a shared ViewModel, and composables only render state and forward intents. That lets iOS replace any Compose screen with SwiftUI later.

The module graph enforces it. `presentation` has no Compose dependency, so a ViewModel *can't* use `@Composable`, `mutableStateOf`, `Color` or `stringResource`: it won't compile. A SwiftUI screen consumes `presentation` exactly as a Compose screen does. And because `presentation` depends on `core` with `implementation`, not `api`, `ui` can't see `core` types either.

Rules that keep it that way:

- ViewModels are only obtained in the top-level screen composable and never passed down (compose-rules).
- ViewModels expose state only as `StateFlow`; `UiState` types are immutable data classes (Konsist).
- `ui` does no date or number formatting: values arrive preformatted in `UiState` (Konsist).
- User-visible strings come from resources (detekt).

## Presentation and UI

- **`AppGraph`** (`presentation/app`) is the object graph: one per process, created by each platform's entry point (`AppGraph.create(context)` on Android in `DamaskApplication`, `AppGraph.create()` on desktop and iOS). It owns the database, repositories, importer and refresher, and has a factory for every ViewModel; the UI never constructs one itself.
- **One database thread.** Every read and write runs on `dbDispatcher` (`Dispatchers.IO.limitedParallelism(1)`), because the repositories and the HLC clock aren't thread-safe.
- **Reactive snapshot.** `AppGraph.library` re-loads the `Library` whenever SQLDelight reports a change to a table it reads (`LibraryRepository.observe`), and `rotation` derives a `Rotation` from it. ViewModels build their `UiState` from `rotation` alone (it carries the snapshot it orders, `rotation.library`), so a screen never mixes two snapshots, and updates after any write with no manual refresh.
- **Navigation** is shared state (`NavState`: the selected tab plus screens pushed on top, and any search Discover should open with, so one screen hands another what to show through navigation rather than through `AppGraph`), owned by `AppViewModel`; every launch opens on Home. Compose renders it in `App.kt`; system back pops it.
- **Window sizes** (`ui/WidthClass.kt`, `ui/TwoPanes.kt`, `ui/Panes.kt`, `ui/Chrome.kt`). The shell measures its width and picks a band. Compact (under 600dp) has bottom tabs and an app bar. Medium (600–839dp) has a navigation rail, with Settings at its foot, and one pane. Expanded (840dp and up, and at least 480dp tall: unfolded foldables, landscape tablets, desktop; a phone on its side is never expanded, however wide) follows the TabletHome and TabletGenres artboards. It has no app bar: a 440dp list pane with its own heading, beside a rounded, tinted detail card. The card is never narrower than 368dp (the player's controls at full size); in narrower expanded windows, such as an open foldable, the list gives up the difference. Home and Played sit beside the playing episode (or its show notes); Categories sits beside the selected category's queue, which is highlighted in the list, with the mini-player at the foot of the card. Screens that aren't part of a pair (Settings, Import, an episode opened from the mini-player) are single panes with the app bar. On Home and Played, an episode you open shows in the right-hand pane (back returns it to whatever's playing); from Categories and Shows it opens full width. Opening another category, show or episode replaces the one showing rather than stacking. The mini-player hides whenever the playing episode is on screen. Now Playing picks one of three arrangements once, from its own size (`ui/screens/PlayerLayout.kt`): stacked (phones), notes beside the player (720dp and wider), or, under 420dp tall (a phone on its side), the show notes view: its compact header (cover, title, progress, compact controls) over the notes. The pieces never ask which arrangement they're in.
- **Downloads** (`presentation/downloads`). `Downloads` is the one orchestrator, on `AppGraph`: `DownloadQueue` runs one transfer at a time with core's `AudioTransfer` (Ktor range requests into a `.part` file, so a stopped download resumes); which one, the free space kept and what counts as failed are `DownloadRules`', and `DownloadSweep` applies auto download and auto delete (core's `DownloadRules`) at start, every 6 hours and 10 s after the library or the network settles. The platform supplies `DownloadPlatform`, as it does `AudioEngine`: the network (Wi-Fi, mobile, roaming, Data Saver), the folder, free space, the streaming cache (temporary copies, and Keep's copy out of it) and a hook to keep the process alive while downloads are pending. Platforms without one get `NoDownloads`: no buttons, nothing dimmed. Progress stays in memory; only the `download` rows are written, so the library reloads on state changes, never on every chunk. `DownloadRequests` holds the one mobile-data question and the snackbars it leads to, which the shell shows.
- **Formatting** happens in presentation (`format/Formats`): every summarised value is a `Summarised(summary, exact)`, and the UI shows the exact value on long press, hover or focus, and as the accessible label (`ExactValueText`).
- **Screens** each obtain their ViewModel once (`viewModel { graph.xViewModel() }`) and pass plain state and callbacks to stateless content, as compose-rules require.
- **The one Android exception:** presentation's `androidMain` bootstrap may import `android.content.Context` (to open the database). Konsist allows that file and nothing else.

## iOS

For v1 the iOS app hosts Compose. `shared/ui` builds the `Shared` framework and exports `presentation`. Xcode calls `./gradlew :shared:ui:embedAndSignAppleFrameworkForXcode`. When the SwiftUI layer arrives, it gets its own framework that exports `presentation` and never `ui`.

## Threading

`DeviceClock`, `ListeningRepository` and `FeedRepository` aren't thread-safe. All database writes are meant to run on one database dispatcher. This gets wired up with the first ViewModels.
