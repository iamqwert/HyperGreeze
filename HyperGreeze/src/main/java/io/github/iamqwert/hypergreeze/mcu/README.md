# `mcu/` — vendored Material Color Utilities

This package is a **port of Google's [`material-color-utilities`](https://github.com/material-foundation/material-color-utilities)** (the HCT colour space, `DynamicScheme` with its `sourceColorHctList`, `TonalPalette`, the 2021 / 2025 / 2026 colour specs, CMF and the other scheme variants). Each file keeps its original `Copyright Google LLC` / Apache-2.0 header — that is deliberate: it marks the file as **vendored, not app code**.

Synced against upstream through `dd62982` (2026-10-15) for the subset the app uses, with two
deliberate reductions:
- **Phone only.** This app never builds a Watch scheme, so the `Platform` parameter and every
  `WATCH` branch are removed rather than carried stale. Rewriting the colour specs to the Phone
  path is behaviour-preserving; `McuColorTest` locks the results against upstream's Java output.
- **No `quantize`.** The seed comes from the platform accent or the user's picker, never from an
  image, so the wallpaper-quantizer modules (and their 2026-11 `PixelCounts` optimisations) are
  not vendored.

CMF accepts a second seed through `Scheme.create(listOf(primaryArgb, secondaryArgb), ...)`; the
app currently passes one, which upstream's `SchemeCmf` treats the same as a repeated second seed.

## Do not hand-edit these files as if they were ours

They implement a fixed colour algorithm; "tidying" them risks silently diverging from the reference the whole theme is calibrated against. Change them only when deliberately syncing an upstream MCU revision, and treat that as a spec update, not a refactor.

## Safety net: `McuColorTest`

`src/test/.../mcu/McuColorTest.kt` locks the derivation against reference values across `4 seeds × 9 styles × 2 specs × light/dark`. Any change here must keep that test green — run `./gradlew :HyperGreeze:testDebugUnitTest` and check it before committing an `mcu/` edit.

## How it fits the app

- The **seed** is *not* computed here — `ThemeEngine` takes it from the platform Material You accent (`android.R.color.system_accent1_500`), or the user's own seed when dynamic colour is off. `Scheme.create` also takes a list of ARGB seeds for CMF's two-source rule.
- This package does the **derivation**: `Scheme.create(seed, variant, dark, spec)` expands that seed into the full role set for the chosen palette style and colour spec — the knobs Compose's built-in `dynamicColorScheme()` does not expose.
- The result (`AppPalette`) is mapped verbatim onto `ColorScheme` by `theme/ComposeTheme.kt`.
