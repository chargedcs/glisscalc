<p align="center">
  <img src="docs/media/glisscalc-logo.png" width="96" height="96" alt="Glisscalc app icon">
</p>

<h1 align="center">Glisscalc</h1>

<p align="center">
  <strong>Android calculation in liquid glass.</strong><br>
  Fast, private, FOSS scientific calculator, programmer calculator, unit converter, and 2D function grapher — part of <strong>Glissuite</strong>.
</p>

<p align="center">
  <a href="#features">Features</a> ·
  <a href="#privacy-by-design">Privacy</a> ·
  <a href="#glissuite">Glissuite</a> ·
  <a href="#performance">Performance</a> ·
  <a href="#getting-started">Getting started</a> ·
  <a href="docs/development.md">Development</a> ·
  <a href="UNLICENSE">Unlicense</a>
</p>

<p align="center">
  <a href="docs/media/calc-dark.webp"><img src="docs/media/calc-dark.webp" width="43%" alt="Glisscalc dark-mode scientific calculator with syntax-highlighted expression, live preview, luminous glass keypad, and floating dock"></a>
  <a href="docs/media/graph-dark.webp"><img src="docs/media/graph-dark.webp" width="43%" alt="Glisscalc dark-mode interactive 2D grapher plotting sine and parabola curves with roots, extrema, coordinate pill, and floating dock"></a>
</p>

<p align="center"><sub>Dark-mode scientific calculator and interactive 2D grapher, captured on an Android 16 emulator.</sub></p>

## Features

- **Exact & scientific calculation.** High-precision `BigDecimal` arithmetic for everyday math (no binary floating-point surprises like `0.1 + 0.2`), contextual percentages (`200 + 15% = 230`), implicit multiplication (`2π`, `3(4+5)`, `2sin(30)`), live real-time preview with auto-closed parentheses, fraction/decimal toggle (`FRAC` / `DEC`), syntax-highlighted operators, and crisp tabular numerals.
- **Collapsible scientific drawer & memory.** Toggle **Sci** and **2nd** for `sin`/`cos`/`tan`, inverse trig, `ln`/`log`, `eˣ`/`10ˣ`, `√`/`∛`, `x²`/`x³`/`xʸ`, `π`, `e`, `n!`, `Ans`, and persistent `MC`/`MR`/`M+` memory across `DEG`, `RAD`, and `GRAD` angle modes.
- **Programmer mode.** Switch in place via the refractive top pill bar for synchronized `HEX`, `DEC`, `OCT`, and `BIN` readouts, selectable `64-bit`/`32-bit`/`16-bit`/`8-bit` word widths, `Signed`/`Unsigned` toggle, bitwise operations (`AND`, `OR`, `XOR`, `NOT`, `<<`, `>>`), and a smart hex keypad that dims digits outside the active radix.
- **Unit converter & Tip Split.** Convert across **12 categories** (**Length**, **Mass**, **Temperature**, **Area**, **Volume**, **Speed**, **Time**, **Data**, **Pressure**, **Energy**, **Power**, and **Angle**) with one-tap swap, live **All units** comparison list, copy/send-to-calculator actions, and a dedicated **Tip & Split** bill calculator.
- **Interactive 2D function grapher.** Plot up to 4 simultaneous `y = f(x)` curves with drag-to-pan, pinch-to-zoom, asymptote-aware curve splitting, automatic root and extrema markers, tap-to-trace coordinate pill readout, quick math token chips, and built-in function presets.
- **History, universal Search & GlissUI glass.** Pin, load, insert, or delete up to 200 locally stored calculations; expand the floating dock **Search** orb to jump across saved history, math/physics constants, and unit categories; and switch between **Liquid glass** / **Frosted glass** and **Glisscalc green** / dynamic **Wallpaper theme** in **Settings**.

<p align="center">
  <a href="docs/media/convert-light.webp"><img src="docs/media/convert-light.webp" width="43%" alt="Glisscalc light-mode unit converter with dual glass cards, floating Swap button, and live all-units conversion list"></a>
  <a href="docs/media/programmer-light.webp"><img src="docs/media/programmer-light.webp" width="43%" alt="Glisscalc light-mode programmer calculator with synchronized HEX, DEC, OCT, and BIN readouts, bitwise operators, and hex keypad"></a>
</p>

<p align="center"><sub>Light-mode unit converter and programmer calculator with synchronized bases, captured on an Android 16 emulator.</sub></p>

## Privacy by design

- **Zero Android permissions.** Glisscalc requests no runtime or install-time permissions at all (only the merged AndroidX `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`).
- **Offline & private.** No account, analytics, network access, cloud backup, or device transfer. Calculation history and preferences stay strictly in app-private storage (`filesDir/history.json`), and calculations are never logged.

## Glissuite

Glisscalc is part of **Glissuite** — a suite of fast, privacy-respecting FOSS Android apps with a unified liquid glass aesthetic — alongside [Glissend](https://worktree.ca/charged/glissend) ([GitHub mirror](https://github.com/chargedcs/glissend)) and [Glisscall](https://worktree.ca/charged/glisscall) ([GitHub mirror](https://github.com/chargedcs/glisscall)). All three apps share the [GlissUI](https://worktree.ca/charged/glissui) design-system backbone ([GitHub mirror](https://github.com/chargedcs/glissui), `dev.gliss:glissui:0.1.0`) for theme tokens, Inter Variable typography, Haze Glass 2.1.0 optics, floating dock physics, shared vector glyphs, and the Settings layout.

## Performance

- **Release APK size:** `3.2 MB` with R8 shrinking enabled (debug APK: `35 MB`).
- **Cold startup (emulator release):** `239–283 ms` on an Android 16 emulator with host OpenGL.
- **120Hz glass budget:** Individual calculator keys use lightweight layered glass gradients and spring press animation without per-key Haze passes, keeping live `hazeGlass` reserved for floating chrome.

## Getting started

Glisscalc supports **Android 13 or later**.

To build and test from source on x86-64 Linux with Nix (with [GlissUI](https://worktree.ca/charged/glissui) checked out beside this repository as `../glissui`, or published via `mavenLocal()`):

```sh
nix develop
./gradlew :app:testDebugUnitTest :app:assembleRelease :app:lintRelease
bash scripts/verify-release.sh
```

See the [development guide](docs/development.md) for emulator smoke tests and release signing.

## Project links

- **Source Code**: [worktree.ca/charged/glisscalc](https://worktree.ca/charged/glisscalc)
- **Source Code (Mirror)**: [github.com/chargedcs/glisscalc](https://github.com/chargedcs/glisscalc)
- **Shared UI Library (GlissUI)**: [worktree.ca/charged/glissui](https://worktree.ca/charged/glissui) ([GitHub mirror](https://github.com/chargedcs/glissui))
- **Companion Apps**: [Glissend](https://worktree.ca/charged/glissend) ([GitHub mirror](https://github.com/chargedcs/glissend)) · [Glisscall](https://worktree.ca/charged/glisscall) ([GitHub mirror](https://github.com/chargedcs/glisscall))

## Licence

Glisscalc’s original code is dedicated to the public domain under the [Unlicense](UNLICENSE). Haze Glass 2.1.0 and the Gradle wrapper use [Apache 2.0](app/src/main/assets/licenses/Apache-2.0.txt). Inter uses the [SIL Open Font License](app/src/main/assets/licenses/Inter-OFL.txt). The APK includes the project licence and [third-party notices](app/src/main/assets/licenses/Third-party.txt).
