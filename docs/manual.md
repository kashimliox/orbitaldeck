# OrbitalDeck User Manual

**English** | [简体中文](manual.zh-CN.md)

This guide covers installation, everyday use, configuration and recovery. It
assumes the APK has already been built or downloaded — see the
[README](../README.md) for build instructions.

---

## 1. Installation

### 1.1 Requirements

- Android 8.0 (API 26) or newer
- A device with a 16:9 landscape display; the layout is designed for 1920×1080
- USB debugging enabled if you install over ADB

### 1.2 Install the APK

```bash
adb install -r OrbitalDeck.apk
```

### 1.3 Make it the home app

Android only allows one home app at a time. Either pick OrbitalDeck in
**Settings → Apps → Default apps → Home app**, or force it from a shell:

```bash
adb shell cmd package set-home-activity com.rphud.launcher/.HomeActivity
adb shell input keyevent KEYCODE_HOME
```

### 1.4 Return to the stock launcher

Nothing is modified system-wide; switching back is enough:

```bash
adb shell cmd package set-home-activity com.android.launcher3/.uioverrides.QuickstepLauncher
```

### 1.5 Uninstall

```bash
adb uninstall com.rphud.launcher
```

---

## 2. Screen layout

```
┌──────────────────────────────────────────────────────────────┐
│  ORBITAL DECK // NAV-07                    MODEL    MEMORY   │
│  LOCAL NODE / STANDBY              [9-dot] [gear]            │
│                                                              │
│  DEEP SPACE / DECK 07                                        │
│  SECTOR 07            18:42      LOCAL        SYS          │
│                       2026.12.08 / MON                       │
│                                                              │
│   ┌────────┐ ┌────────┐ ┌────────┐ ┌────────┐                │
│   │ GAME   │ │ STREAM │ │EMULATOR│ │LIBRARY │                │
│   └────────┘ └────────┘ └────────┘ └────────┘                │
│   ┌────────┐ ┌────────┐ ┌────────┐ ┌────────┐                │
│   │BROWSER │ │  SOFT  │ │ SYSTEM │ │ POWER  │                │
│   └────────┘ └────────┘ └────────┘ └────────┘                │
│                                                              │
│  CPU LOAD xx%                          BATTERY xx%            │
│  POWER STATE / CHARGING                BATTERY TEMP xx.x C    │
│                                                              │
│                    ● ○ ○        [dock: 4 icons]              │
└──────────────────────────────────────────────────────────────┘
```

Two controls live in the top-right corner at all times:

- **9-dot button** — open the application drawer
- **gear button** — open settings

---

## 3. Gestures

| Gesture | Action |
|---|---|
| Tap an icon | Launch the application |
| Swipe left / right | Previous / next page |
| Short fast flick | Also switches page (velocity based) |
| Swipe up | Application drawer |
| Swipe down | Settings |
| Long-press an icon, hold | Context menu |
| Long-press an icon, drag | Reorder (swaps with the drop target) |
| Long-press an empty cell | Add app / all apps / settings |
| Back | Close drawer → first page → stays on home |

---

## 4. Home screen

### 4.1 Pages

Three pages ship by default:

1. Curated page — the eight slots you arrange yourself
2. Emulator page — filled automatically from the emulator list
3. Software page — filled automatically from the remaining applications

The dots under the grid show the current page. Pages grow automatically when
new applications are installed; there is no manual page management yet.

### 4.2 Slots and menus

- Tapping a slot launches its application, opens its folder, or opens the
  battery page for the `POWER` slot.
- Long-pressing without moving opens a menu: **Open**, **App info**,
  **Remove from home**.
- Long-pressing an empty slot offers **Add application**, **Applications**,
  **Settings**.

### 4.3 Dock

Four fixed slots at the bottom. Long-press for the menu; drag to swap two dock
entries.

---

## 5. Folders

Two folders exist: `EMULATORS` and `SOFT`.

- Opening a folder lists its applications; tap one to launch it.
- Membership is edited in **Settings → Edit emulator folder** /
  **Edit software folder**: tick or untick applications in the list.
- Newly installed applications are classified automatically — anything whose
  package name looks like an emulator goes to `EMULATORS`, everything else to
  `SOFT`.

---

## 6. Application drawer

Open it with the 9-dot button or an upward swipe.

- Lists every launchable package with its icon and name
- Type in the search box to filter by display name or package id
- Tap to launch; the launcher returns to the home screen afterwards

---

## 7. Settings

Open it with the gear button, a downward swipe, or from the app list
(`OrbitalDeck settings`).

| Item | What it does |
|---|---|
| Grid | Cycles 4×2 → 5×2 → 6×2 → 4×3 → 5×3 |
| Show app labels | Turns icon labels on or off |
| HUD monochrome icons | Tints every icon to the accent colour |
| Accent hue | Opens the spectrum picker |
| Emulator folder | Shows how many applications it contains |
| Software folder | Same |
| Edit emulator folder | Checkbox list of all applications |
| Edit software folder | Same |
| Refresh application list | Re-scans installed packages |
| Language | System / English / 简体中文 |
| Reset layout to defaults | Restores the shipped arrangement |

### 7.1 Accent colour

`Accent hue` opens a dialog with a full 360° spectrum strip and a slider.

- Drag the slider; the label shows `Hue 235°  ACCENT #C761FF`
- The white marker on the strip follows the value
- **Apply** saves, **Reset** returns to 190° (cyan), **Cancel** discards

Every derived colour follows the hue: HUD strokes, clock halo, horizon glow,
card borders, the warm counter-accent, secondary text, the background gradient
and the tinted icons.

### 7.2 Language

`Language` offers **System**, **English** and **简体中文**. The choice is stored
per application and applied when each screen is created, so the whole interface
— home chrome, menus, drawer, folders and settings — switches without
restarting the process.

---

## 8. Live readouts

The HUD shows real device state, refreshed every five seconds.

| Readout | Meaning | Source |
|---|---|---|
| `CPU LOAD` | CPU utilisation since the previous sample | `/proc/stat` |
| `POWER STATE / …` | Charging or on battery | battery status broadcast |
| `BATTERY` | Battery percentage | `BatteryManager` |
| `BATTERY TEMP` | Battery temperature in °C | battery status broadcast |
| `MEM USED` | Memory in use | `/proc/meminfo` |
| Top-right model name | Device model | `Build.MODEL` |

A value that cannot be read shows `--`. The temperature shown is the **battery**
temperature: SoC thermal zones under `/sys/class/thermal` are unreadable for
ordinary applications on most Android builds.

---

## 9. Troubleshooting

| Symptom | What to do |
|---|---|
| Home button returns to the old launcher | Re-apply the home activity with the ADB command in §1.3 |
| An icon opens nothing | The application was uninstalled; long-press → Remove, then re-add |
| Icons are hard to tell apart | Settings → turn **HUD monochrome icons** off |
| Text is too small | Settings → change the grid to 4×3 or 5×3 |
| Interface is in the wrong language | Settings → Language → System |
| Launcher behaves oddly | Settings → **Refresh application list**, then **Reset layout to defaults** |

If the launcher stops responding entirely, press Home or re-apply the default
home activity; the settings can always be restored from a shell:

```bash
adb shell am start -n com.rphud.launcher/.SettingsActivity
```

---

## 10. Known limitations

- No home-screen widgets — the clock and readouts are drawn, not widgets
- Drag cannot move an icon across pages
- Pages are created automatically; no manual page creation or deletion
- No layout export or import
- Designed for 1920×1080 landscape; portrait squeezes the grid
- Battery temperature is shown instead of SoC temperature
---

## 9. Regenerating the screenshot

`docs/screenshot.png` is a real device capture. To refresh it after UI changes:

```powershell
$adb = "D:\Android\SDK\platform-tools\adb.exe"
& $adb install -r build\OrbitalDeck.apk
& $adb shell cmd package set-home-activity com.rphud.launcher/.HomeActivity
& $adb shell input keyevent KEYCODE_HOME
& $adb exec-out screencap -p > docs\screenshot.png
```

The device must have its lid open; a closed clamshell leaves the panel powered
off and `screencap` returns an all-black image.
