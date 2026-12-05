# Working on Damask

Notes for coding agents (and people) changing this repo. The *what* and *why* live in [docs/](docs/):
[spec](docs/spec.md), [architecture](docs/architecture.md), [decisions](docs/decisions.md),
[guardrails](docs/guardrails.md), [playback](docs/playback.md), and [flows](docs/flows/README.md),
which follow each thing a person does through the code, step by step.

## Before you commit

- `./gradlew check` must pass. Commit only when it exits 0. It runs the tests, detekt with the
  project's own rules, compose-rules, Konsist layering tests and Licensee.
- After changing anything in `detekt-rules`, run `./gradlew --stop` first: the daemon caches the plugin.
- Update `docs/` in the same commit as the code: the spec for behaviour, `decisions.md` for the why.
- Schema changes need `migrations/<n>.sqm`, then `./gradlew :shared:core:generateCommonMainDamaskDatabaseSchema`.

## Layers

`core` (rules, database, feeds) ← `presentation` (ViewModels, UiState, all formatting; no Compose)
← `ui` (Compose; never imports `core`) ← the apps. The checks enforce this; don't work around them.

## Keep it DRY

Wet code is a bug waiting to happen: two copies drift, and one gets the fix. Most of the
duplication found in this repo had already drifted (different wording, spacing, rounding, or a
rule applied in one copy and not the other), so treat a copy as a bug, not a style issue.

- **Start from the flow.** Before changing what happens when someone does something, read its
  page in [docs/flows](docs/flows/README.md): it links the code for every step and the rules it
  uses, so you change the one place rather than adding a copy. Update the page in the same
  commit; `FlowDocsTest` fails on links to code that has moved and on copied values.
- **Know what exists before you write anything.** Read the docs for the area first
  ([architecture](docs/architecture.md) for where things live, [decisions](docs/decisions.md) for
  why, the [spec](docs/spec.md) for the behaviour), then search the code for the names, maths,
  strings and UI you're about to write. Do this every time, not just for new files: a
  "small" inline rule is the usual way a second copy starts.
- **Reuse beats repetition, even at the cost of a refactor.** If something close exists, change
  it to fit: add a parameter, generalise the type, move it to the layer both callers can reach,
  or pull it out of the screen it's buried in. A mild refactor now is cheaper than two copies
  forever. Write a new copy only when the two things genuinely differ, and say why in a comment
  or in `decisions.md`.
- **One rule, one stack.** The same applies across platforms and libraries: if Android, desktop
  and a library each need the same behaviour (networking, error wording, media keys), it lives
  once in shared code and the platforms adapt to it, rather than each configuring its own.
- **Fix the duplication you find.** Spotted a copy while doing something else? Merge it in the
  same change if it's small, and mention it; otherwise say so, rather than adding a third.
- **Search first.** Before adding a composable, a mapping, a helper or a string, grep for an
  existing one: `ui/components` for UI pieces (`AnchoredMenu` for any dropdown, `SegmentedChoice`,
  `metaLine` for "a · b", `HandedDown.kt` for intents handed down), `ui/screens/Common.kt` for
  shared screen states, `presentation/format` for formatting, `core` for rules. If something close exists, extend it
  with a parameter rather than copying it.
- **Same interaction, same component.** If two screens let you do the same thing (pick a genre,
  play an episode, show an empty state, highlight a selected row), they use one component. For
  example, the genre picker is `CategorySheet` wherever a show's genre is chosen.
- **Same data, same model.** Don't add a second `UiState` type for something that already has one
  (`CategoryOptionUi`, `EpisodeRowUi`, `Summarised`, `ArtworkFallback`).
- **The second copy is the signal.** The second time you write the same thing, pull it out. Don't
  wait for a third.
- **Constants and tokens live once.** Sizes, colours, alphas and timings in `ui/theme`; strings
  in `strings.xml` (one key per piece of English, used by every app, the car included); time
  units and calendar lengths in `core/model/Time.kt`; date and number formatting in
  `presentation/format`.
- **The build is written once too.** Targets, SDK levels and the bytecode level come from
  `build-logic` (`damask.kmp-library`, `damask.android-app`); versions from the catalog; the app's
  name and version (Google Play's) from `gradle.properties`. Code shared by two platforms goes in
  `nonAndroidMain` or `jvmAndAndroidMain`, not in two copies.
- **Splitting for detekt's limits (11 functions per file, 120-character lines) isn't
  duplication.** Split by responsibility into a new file; never copy to get under a limit.

## Keep it SOLID-ish

- One job per class. ViewModels shape state and forward intents; repositories read and write; `Rotation` orders;
  engines only play.
- Depend on the interface where a platform differs (`AudioEngine`, `DriverFactory`), not on the
  implementation.
- Composables take plain state and callbacks. Only a screen's top composable holds a ViewModel.

## House style

- Copy is plain, friendly English. Never name Pocket Casts (or any other app) in the product.
- No hard-coded dp, colours or user-visible strings outside `ui/theme` and resources; the lints fail them.
- Every interactive element has a role and a label, and a 48dp touch target.
