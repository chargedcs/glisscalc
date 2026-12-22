# Development

Glisscalc is a single-module Kotlin and Jetpack Compose Android calculator, converter, and grapher and part of **Glissuite**, backed by the shared [GlissUI](https://worktree.ca/charged/glissui) design-system library ([GitHub mirror](https://github.com/chargedcs/glissui), `dev.gliss:glissui:0.1.0`). When `../glissui` is checked out beside this repository, `settings.gradle.kts` automatically substitutes it as a Gradle composite build; otherwise it falls back to `mavenLocal()`. Override the path with `-PglissuiDir=<path>` or `GLISSUI_DIR`.

| Path | Purpose |
| --- | --- |
| `app/src/main/kotlin/dev/glisscalc/calc/` | `MathEngine`, `ProgrammerEngine`, `UnitConverter`, `GraphEngine`, `CalcStore` |
| `app/src/main/kotlin/dev/glisscalc/ui/` | `CalcHome`, `CalculatorTab`, `ConverterTab`, `GraphTab` |
| `app/src/test/kotlin/dev/glisscalc/calc/` | JVM unit tests for math, programmer, converter, and graph engines |
| `scripts/` | Release verification, signing helper, and emulator UI smoke tests |
| `docs/` | Development guide and README media |

## Build & test on NixOS

From the repository root, use the pinned Nix development shell and the Gradle wrapper:

```sh
nix develop
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:lintRelease
bash scripts/verify-release.sh
```

On other systems, use JDK 17, Android SDK Platform 37.1, and Build Tools 36.0.0. Set `ANDROID_HOME` to the SDK directory, then run the Gradle wrapper.

## Emulator smoke tests

Create a disposable API 36 AVD in a separate shell:

```sh
sdk="$(nix build .#emulator-sdk --no-link --print-out-paths)/libexec/android-sdk"
ANDROID_HOME="$sdk" "$sdk/cmdline-tools/23.0/bin/avdmanager" create avd \
  --name glisscalc-test --package 'system-images;android-36;default;x86_64' --device pixel_7
ANDROID_HOME="$sdk" "$sdk/emulator/emulator" @glisscalc-test -port 5554 -no-snapshot -gpu host
```

Run from the development shell with the emulator booted:

```sh
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
bash scripts/smoke-ui.sh emulator-5554
bash scripts/smoke-ui.sh emulator-5554 --large-text
```

The debug demo pre-seeds synthetic calculation history and sample graphed functions strictly in memory (`BuildConfig.DEMO_ALLOWED`).

## Release signing

```sh
bash scripts/sign-release.sh work/releases/glisscalc-0.1.0.apk
bash scripts/sign-release.sh work/releases/glisscalc-0.1.0.apk --install <adb-serial>
```

Override defaults with `GLISSCALC_KEYSTORE`, `GLISSCALC_KEYSTORE_PASS`, or `GLISSCALC_KEY_ALIAS` if needed.
