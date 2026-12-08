# OrbitalDeck

**English** | [简体中文](README.zh-CN.md)

**A deep-space HUD launcher for handheld Android devices.**

[![Latest release](https://img.shields.io/github/v/release/kashimliox/orbitaldeck?label=download&color=63E7FF)](https://github.com/kashimliox/orbitaldeck/releases/latest)
[![License](https://img.shields.io/badge/license-MIT-63E7FF)](LICENSE)
[![minSdk](https://img.shields.io/badge/minSdk-26-63E7FF)](#build)

Download the latest APK from
[**Releases**](https://github.com/kashimliox/orbitaldeck/releases/latest).

OrbitalDeck is a complete home-screen replacement built around a single idea:
the system shell should feel like the cockpit of a spacecraft, not a phone
menu. Every surface — background, clock, application grid, folders, dock — is
rendered procedurally on a single `Canvas`, so the launcher carries no theme
engine, no icon-pack dependency and no widget host.

It was developed and tested on a **Retroid Pocket Flip 2** (Android 13,
1920×1080 landscape), and is designed for 16:9 Android gaming handhelds in
general.

![OrbitalDeck home screen](docs/screenshot.png)

*Captured on a Retroid Pocket Flip 2 running an earlier build. The live
telemetry readouts, accent colour and language selection described below are
newer than this capture; see [docs/manual.md](docs/manual.md) for the current
layout.*

**Documentation:** [User manual](docs/manual.md) · [中文手册](docs/manual.zh-CN.md)

---

## 1. Characteristics

| Property | Value |
|---|---|
| Package | `com.rphud.launcher` |
| Minimum SDK | 26 (Android 8.0) |
| Target SDK | 33 |
| APK size | ≈ 37 KB |
| Runtime dependencies | none (framework APIs only) |
| Build system | `aapt2` + `javac` + `d8` + `apksigner` |
| Layout storage | JSON in `SharedPreferences` |
| License | MIT |

The launcher deliberately avoids AppCompat, Kotlin, Gradle and third-party
libraries. The complete application is roughly 1,500 lines of Java across six
classes, which keeps both the APK and the build pipeline small and auditable.

---

## 2. Feature set

### Home screen

- **Three swipeable pages.** Page 1 is user-curated; pages 2 and 3 are populated
  automatically from the installed application set (emulators first, then
  everything else). Page position is shown with HUD indicator dots.
- **Configurable grid.** 4×2, 5×2, 6×2, 4×3 or 5×3, applied immediately and
  persisted across restarts.
- **Drag-to-reorder.** Long-press an icon to pick it up, drag to another cell and
  release to swap the two entries.
- **Context menus.** Long-press without dragging opens *Open / App info /
  Remove from home*. Long-pressing an empty cell offers *Add application /
  Applications / Settings*.
- **Folders.** Two built-in archives — `EMULATORS` and `SOFT` — whose membership
  is edited in Settings. Newly installed applications are classified and filed
  automatically.
- **Dock.** Four fixed slots, reorderable by drag, each with its own menu.
- **Corner controls.** Persistent gear and drawer buttons in the top-right, so
  the settings are always one tap away.

### Personalisation

- **Accent hue** — one spectrum slider shifts every colour in the deck
- **HUD icons** — every application tinted to a single accent, with a switch to
  restore the original artwork
- **Interface language** — System / English / 简体中文, applied per screen
- **Grid and labels** — five grid presets and a label toggle

### Live device data

- Battery percentage and charging state
- Battery temperature in °C
- CPU utilisation sampled from `/proc/stat`
- Memory usage from `/proc/meminfo`
- Device model in the header

Values refresh every five seconds and fall back to `--` when unavailable.

### Navigation

| Gesture | Result |
|---|---|
| Swipe left / right | Previous / next page |
| Swipe up | Application drawer |
| Swipe down | Settings |
| Tap | Launch |
| Long-press, hold | Context menu |
| Long-press, drag | Reorder |
| Back | Close drawer → previous page → no-op |

### Application drawer

A searchable list of every launchable package, matching on display name and on
package id, with live filtering as the query is typed.

### Settings

Grid dimensions, label visibility, HUD icon toggle, accent hue, folder
membership (checkbox list of all installed applications), application-list
refresh, interface language and full layout reset.

Two always-visible corner buttons open the drawer and the settings, so nothing
depends on remembering a gesture.

### Visual system

Procedural star field, planetary horizon rim, scanline overlay, vignette, HUD
corner brackets, side tick scales, telemetry captions and a glowing 24-hour
clock. All elements scale from a 1920×1080 design space, so the interface
remains proportional on other 16:9 panels.

### Live telemetry

The HUD readouts show real device state, refreshed every five seconds:

| Field | Source |
|---|---|
| Battery level | `BatteryManager` capacity property |
| Power state | `ACTION_BATTERY_CHANGED` plugged extra |
| Battery temperature | `EXTRA_TEMPERATURE` (tenths of °C) |
| CPU load | delta of `/proc/stat` between samples |
| Memory used | `/proc/meminfo` (total − available) |
| Device name | `Build.MODEL` |

SoC thermal zones under `/sys/class/thermal` are usually unreadable for
unprivileged apps, so battery temperature is reported instead and labelled
accordingly. Fields that cannot be read fall back to `--`.

### Interface language

The launcher ships with English and Simplified Chinese. Settings → `Language`
offers *System*, *English* and *简体中文*; the choice is stored per app and
applied through `attachBaseContext`, so every screen — home chrome, menus,
drawer, folders and settings — switches without restarting the process.

All user-visible strings live in `res/values/strings.xml` (English) and
`res/values-zh-rCN/strings.xml` (Chinese); adding a translation only requires
another `values-<locale>` directory and one entry in `Lang`.

### Accent colour

The whole deck is driven by a single hue. Settings → `Accent hue` opens a
spectrum slider; dragging it shifts every derived colour — HUD strokes, clock
halo, horizon glow, card borders, warm counter-accent, secondary text, the
background gradient and the monochrome app icons — so the interface stays
coherent at any hue.

The value is stored as a float (degrees, 0–359), defaults to 190° and can be
reset from the picker.

### Icon treatment

Every installed application is rendered with two layers: a shared cut-corner HUD
plate and the application's own artwork converted to a monochrome cyan ramp by a
colour matrix. The result is a uniform icon system in which applications remain
recognisable without introducing foreign palettes into the deck.

The conversion is cached per package and size, and can be switched off in
Settings (`HUD monochrome icons`), in which case the original artwork is drawn
instead.

### Motion

The shell is animated at a target of 30 fps, suspended whenever the window is
not visible:

- counter-rotating dashed ring and radar spoke behind the application grid
- a slow vertical scan band sweeping the panel
- twinkling star field and flowing side tick scales
- breathing clock halo, horizon glow and active page dot
- press feedback: tiles scale down and their frame brightens
- launch flash: a short cyan pulse before an application opens

---

## 3. Build

### Requirements

- JDK 17 or newer (`JAVA_HOME`, or an Android Studio installation)
- Android SDK containing `platforms;android-34` and `build-tools;35.0.0`
  (`ANDROID_SDK_ROOT` / `ANDROID_HOME`, or a standard install location)

### Command

```powershell
pwsh -NoProfile -File build.ps1
```

The script resolves the JDK and SDK, compiles resources and sources, dexes,
aligns and signs the package. Output:

```
build/OrbitalDeck.apk
```

On first run a local signing key is generated at `keystore/debug.keystore`; the
directory is excluded from version control. No network access is required.

### Manual steps performed by the script

1. `aapt2 compile` — compile `res/` into a resource archive
2. `aapt2 link` — link resources against `AndroidManifest.xml`, emit `R.java`
3. `javac` — compile application sources and generated resources
4. `d8` — dex, minimum API 26
5. `zipalign` + `apksigner` — align and sign

---

## 4. Installation

Download `OrbitalDeck.apk` from [Releases](https://github.com/kashimliox/orbitaldeck/releases/latest)
and install it, or build locally and install:

```bash
adb install -r build/OrbitalDeck.apk
adb shell cmd package set-home-activity com.rphud.launcher/.HomeActivity
adb shell input keyevent KEYCODE_HOME
```

Return to the stock launcher:

```bash
adb shell cmd package set-home-activity com.android.launcher3/.uioverrides.QuickstepLauncher
```

Remove:

```bash
adb uninstall com.rphud.launcher
```

### Signing

Release APKs must be signed with the same key across versions, otherwise Android
refuses to upgrade an installed copy. The build script looks for
`keystore/release.keystore`:

```powershell
$env:HUD_KEYSTORE_PASS = "<store password>"
$env:HUD_KEY_ALIAS     = "orbitaldeck"
$env:HUD_KEY_PASS      = "<key password>"
pwsh -NoProfile -File build.ps1
```

If that file is absent the script falls back to an auto-generated debug key and
prints a warning; such builds are for local testing only and cannot upgrade an
official release. The `keystore/` directory is git-ignored — never commit it.

---

## 5. Architecture

```
src/com/rphud/launcher/
  Core.java               application repository, icon cache, JSON layout store,
                          folder classification, install-time synchronisation,
                          hue-derived palette
  Telemetry.java          battery, temperature, CPU and memory sampling
  Lang.java               interface language resolution and context wrapping
  HomeView.java           canvas home screen: background, clock, grid, dock,
                          paging, drag and drop, gestures, motion layers
  HomeActivity.java       fullscreen host, system-bar handling, context menus,
                          slot read/write
  AppDrawerActivity.java  application list with live search
  FolderActivity.java     folder contents
  SettingsActivity.java   grid, labels, icons, hue, language, folders, reset
```

Layout is serialised as JSON and stored under the `hud_launcher` preferences
file (`layout_v1` key). The model is intentionally flat — a list of pages, each
a list of slots, plus a dock list and a folder map — so that backup, migration
and external tooling remain straightforward.

---

## 6. Roadmap

The following items are known gaps rather than defects, listed in the order they
are expected to be addressed:

1. Cross-page drag and drop
2. Manual page creation, deletion and reordering
3. Home-screen widget host
4. Launcher-side icon pack support (Apex `appfilter.xml`)
5. Layout export and import
6. Responsive layout for portrait and non-16:9 panels

Contributions targeting any of these are welcome; see
[CONTRIBUTING.md](CONTRIBUTING.md).

---

## 7. Verification status

Validated on hardware (Retroid Pocket Flip 2, Android 13) through automated
input injection and screenshot comparison:

- installation, first launch, and survival of process restarts
- application launch from grid, folder and drawer
- page switching, drawer and settings gestures
- long-press menus and drag-to-reorder
- grid reconfiguration and persistence across restart
- accent hue resolution across the full 360° range
- string resolution in both locales (`ORBITAL DECK` / `轨道甲板`)
- live telemetry matched against `dumpsys battery` (level 100 %, 26.2 °C)

Rendering was additionally checked against the reference design for luminance
distribution and HUD accent coverage.

The screenshot in this README predates the telemetry, hue and language work —
those were verified through logs and resource dumps while the device panel was
unavailable, and the capture will be refreshed on the next open-lid session.

---

## 8. License

Released under the MIT License. See [LICENSE](LICENSE).

