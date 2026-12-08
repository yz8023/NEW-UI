<img src="docs/images/cover.png" alt="NEW UI: one page of code, two design languages">

# NEW UI

> 🤖 **AI assistants**: read [AGENTS.md](AGENTS.md) first — ask the user for their goal (build on this template / apply this UI to an existing project / partial reference) before writing any code.

English | [简体中文](README.zh-CN.md)

NEW UI is a Jetpack Compose app template. Pages are written once and can switch between a Miuix look and a Material 3 look.
Author: **Forinxy**. The template is built on [ZeroUI](https://github.com/Xocio/ZeroUI) by Xocio — see [Referenced projects](#referenced-projects) for the full list.

## Screenshots

<p align="center">
  <img src="docs/images/welcome.png" width="31%" alt="Welcome page">
  <img src="docs/images/home-miuix.png" width="31%" alt="Home page in the Miuix style with a Liquid Glass bottom bar">
  <img src="docs/images/home-dark.png" width="31%" alt="Home page in the Miuix style, dark">
</p>
<p align="center"><sub>Welcome · Miuix with a Liquid Glass bar · Dark</sub></p>

<p align="center">
  <img src="docs/images/home-material.png" width="31%" alt="Home page in the Material 3 style">
  <img src="docs/images/theme-settings.png" width="31%" alt="Theme settings">
  <img src="docs/images/glass-intensity.png" width="31%" alt="Glass intensity page">
</p>
<p align="center"><sub>Material 3 · Theme settings · Glass intensity</sub></p>

## What is inside

- `:kit`: the reusable design system. Theme, components, navigation, motion and Liquid Glass.
- `:app`: the template app. Welcome flow, home, component gallery, feature settings, app settings, theme settings and an about page.
- `:baselineprofile`: generates the Baseline Profile and measures cold start and frame timing.

## Features

- Home: status card, drag-to-reorder cards, pull to refresh, app settings from the top right.
- Theme: light and dark, dynamic color, custom seed color, pure black.
- Interface: icon style, UI scale, list density, smooth corners, top bar style, dialog position, page background image.
- Navigation: docked, floating or Liquid Glass bottom bar, side rail on wide screens, tab order and visibility.
- Motion and gestures: reduced motion, page transitions, predictive back, haptics, refresh rate.
- Appearance sharing: export a share code, apply one, reset to defaults.
- Other: languages, crash logs, update check against GitHub Releases, hiding the launcher icon, open source license list.
- Pages are restored after rotation and process death.
- Languages: English, Simplified Chinese and Russian.

## Performance

The same 120-line settings page, written once against the plain libraries and once with NEW UI, release builds, measured on a Pixel 9 Pro emulator (Android 15). NEW UI serves both styles from one page and costs about the same at runtime as using a library directly.

<img src="docs/images/perf-libraries.png" width="720" alt="NEW UI against plain Material 3 and plain Miuix">

The template app against the release build of another UI template of the same kind (labelled Other), both on a Miuix-style home page:

<img src="docs/images/perf-templates.png" width="720" alt="NEW UI template against another UI template">

Shipping both styles makes the release APK about 0.2 MB larger than the same page on a single library. Fixing one style with `-Pzeroui.style` brings that back down. Emulator numbers are only good for relative comparison.

## Requirements

- JDK 21
- Android SDK 37
- Android 7.0 (API 24) and above. Some visual effects need Android 13.

## Common commands

```bash
./gradlew :app:assembleDebug
./gradlew testDebugUnitTest lintDebug
bash tools/ci.sh
```

`tools/ci.sh` runs every gate in order. CI runs the same script.

| Step | What runs |
| --- | --- |
| Unit tests and lint | `testDebugUnitTest`, `lintDebug`, `assembleDebug` |
| Token check | `node tools/check/tokens.cjs check` |
| Public API | `node tools/api/api.cjs check` |
| Size limit | `node tools/size/check.cjs`, limits in `tools/size/limits.json` |

When the public API or the token baseline changes on purpose, run `node tools/api/api.cjs dump` or `node tools/check/tokens.cjs update`.

## Fixing one style

```bash
./gradlew assembleRelease -Pzeroui.style=miuix
./gradlew assembleRelease -Pzeroui.style=material
```

Without the property both styles are kept and can be switched in theme settings.

## Feature guideline

Every feature added on top of NEW UI must work across ALL THREE interface styles —
Liquid Glass, Miuix and Material 3. Concretely: style your component with kit
tokens/components (never hard-coded colors or opaque blocks), verify it renders in
each style, and test both with the theme link ON and OFF (per-style configs change
independently). "It looks right in the style I use" is not done; "it applies to all
three themes" is done.

## Measuring

`tools/size/dex-methods.cjs` counts the method references of an APK.

## Baseline Profile

The profile lives at `app/src/release/generated/baselineProfiles/baseline-prof.txt` and ships with release builds. After a larger change to the UI or the dependencies, connect an emulator on API 33 or above, or a rooted device, and regenerate it:

```bash
./gradlew :app:generateReleaseBaselineProfile
```

To compare cold start and frame timing with and without the profile (on an emulator, add `-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR`):

```bash
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
```

## Quick start

### Option A — clone the whole template and ship (fastest)

```bash
git clone --depth=1 https://github.com/yz8023/NEW-UI.git MyNewApp
cd MyNewApp && rm -rf .git
```

Open the folder in Android Studio and press **Run** — the full stack works out of the
box: Liquid Glass / Frosted / standard materials, three glass themes with per-theme
configs and theme link, appearance snapshots, gallery, wallpapers and the welcome flow.

Then make it yours:

1. `settings.gradle.kts` → `rootProject.name`.
2. `app/build.gradle.kts` → `namespace`, `applicationId`, `versionName`; rename the
   `com.zeroui.template` package (Refactor → Rename in Android Studio).
3. Replace `app_name`, `ic_logo` and the `ic_launcher_*` images.
4. Replace the welcome-flow agreement text and implement your own `SetupChecks`.
5. Change `AppRepository` in `AppSettingsScreen.kt`; add feature pages under
   `feature/tools` (see the [architecture notes](docs/ARCHITECTURE.md)).

### Option B — reuse only the `:kit` design system in your own app

```kotlin
// 1. Get the kit into your project (git submodule or copy the folder),
//    then in your settings.gradle.kts:
include(":kit")

// 2. In your module's build.gradle.kts:
dependencies {
    implementation(project(":kit"))
}
```

```kotlin
// 3. One line for the theme (dark mode, Miuix/Material styles, Monet, scale):
ZeroTheme(settings.toThemeSettings()) {
    // 4. One line for the glass shell: every Card / ListCard / Switch /
    //    Slider / Dialog inside refracts the same backdrop automatically.
    ShellGlassHost(
        page = pageBackground,                       // wallpaper bitmap (optional)
        liquidEnabled = glassMode == GlassMode.Liquid,
        frostedEnabled = glassMode == GlassMode.Frosted,
    ) {
        YourApp()
    }
}
```

Frequently used kit pieces:

| Need | Use |
| --- | --- |
| Glass card / list section | `Card`, `ListCard`, `ListSection`, `CardSlice` |
| Settings rows | `SwitchPreference`, `DropdownPreference`, `ArrowPreference` |
| Buttons | `Button`, `TextButton`, `IconButton` (dyeable, never flat blocks) |
| Dialogs & sheets | `WindowDialog`, `WindowBottomSheet` via `GlassDialogHost` |
| Sliders | `LiquidSlider` (stateless, connect directly to your state) |
| Tabs | `TabRow` |
| Page wallpaper | `rememberPageBackground()` + `ShellGlassHost(page = …)` |

Settings persistence: copy `AppSettings` + `SettingsCodec` + `SettingsRepository`
from `:app` — a versioned, migration-safe JSON store with backups.

### Build flavors and R8

- Release builds enable R8 and resource shrinking by default. For a debuggable
  unminified build: `./gradlew assembleRelease -Pzeroui.minify=false`.
- Pre-style a single look: `./gradlew assembleRelease -Pzeroui.style=material`
  (without the property both styles ship and stay switchable).
- CI gate: `tools/ci.sh` runs unit tests, lint and the token/API boundary checks.

## Projects using NEW UI

- [CZero](https://github.com/Xocio/CZero)

## Referenced projects

This app stands on the following open-source projects. Every author is credited in the app's About page as well.

| Project | Author | Purpose | License |
| --- | --- | --- | --- |
| [ZeroUI](https://github.com/Xocio/ZeroUI) | Xocio | The Compose app template this project is based on | Apache-2.0 |
| [SukiSU](https://git.zako.shirkneko.top:20004/shirkneko/SukiSU) | shirkneko | Contributor wall display reference | GPL-3.0 |
| [Miuix](https://github.com/compose-miuix-ui/miuix) | yukonga | Compose components behind the Miuix style | Apache-2.0 |
| [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) | kyantm | Backdrop sampling and blur/refraction for Liquid Glass | Apache-2.0 |
| [Shapes](https://github.com/Kyant0/AndroidLiquidGlass) | kyantm | Continuous-curvature shapes for cards and glass | Apache-2.0 |

## Credits

- [KernelSU](https://github.com/tiann/KernelSU): the UI architecture borrows heavily from its manager's dual Miuix and Material implementation.
- [Jetpack Compose](https://developer.android.com/compose) and [Material Design](https://m3.material.io/).

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Compatibility matrix](docs/compat-matrix.md)
- [License](LICENSE): Apache-2.0
- [Third-party notices](THIRD_PARTY_NOTICES.md)
