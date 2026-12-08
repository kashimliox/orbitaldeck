# Changelog

## v1.0.6 — 2026-12-08

### Fixed

- The `POWER` tile on the home screen was treated as an empty slot because its
  value is blank, so it drew no icon and opened the empty-slot menu instead of
  the battery page
- `POWER` now renders a HUD power glyph that follows the accent hue

### Process

- Release notes are now bilingual (Chinese + English); the rule and the
  publishing script live in `docs/RELEASING.md` and `tools/release.ps1`

## v1.0.5 — 2026-12-08

### Added

- **Live telemetry** — battery level, charging state, battery temperature, CPU
  load, memory usage and device model, refreshed every five seconds from
  `BatteryManager`, `/proc/stat` and `/proc/meminfo`
- **Accent hue theming** — a spectrum picker drives every colour in the deck:
  HUD strokes, clock halo, horizon glow, panel borders, warm counter-accent,
  secondary text, background gradient and icon tint
- **HUD icon treatment** — installed application icons are converted to a
  monochrome accent ramp over a shared cut-corner plate; can be switched off
- **Interface language** — System / English / 简体中文, applied per screen
  through `attachBaseContext`
- **Corner controls** — persistent gear and drawer buttons in the top-right
- **Motion layer** — rotating dashed ring and radar spoke, vertical scan sweep,
  twinkling star field, flowing side ticks, breathing clock halo and page dot,
  press-scale feedback, launch flash and per-tile travelling current
- **Adaptive launcher icon** with twelve hue variants kept in sync with the
  selected accent
- **Documentation** — English and Chinese user manuals, screenshots for the
  layout, drawer, settings and folder screens

### Changed

- Page swiping now uses velocity-aware fling detection, rubber-band edges at
  both ends and distance-proportional snap duration
- Rendering moves the static background to a View layer and pre-renders the
  clock halo, cutting median frame time during gestures from 20 ms to 8 ms
- Strings fully externalised into `res/values` and `res/values-zh-rCN`

### Fixed

- Home screen pages were not switching: only one page existed while three page
  dots were drawn
- Page snap animation started from the target offset, so the transition jumped
- `getLaunchIntentForPackage` returned `null` for every package on Android 13
  until `QUERY_ALL_PACKAGES` and the `<queries>` block were declared
- `ListActivity` screens crashed on launch because the custom layout was missing
  `android.R.id.list`
- Settings and drawer entries rendered without an icon
- The POWER tile was treated as an empty slot (its value is blank), so it drew
  no icon and opened the empty-slot menu instead of the battery page
- CPU load showed `--` on the first frame because `/proc/stat` needs two samples

### Known limitations

- No home-screen widgets
- Drag cannot move an icon across pages
- Pages are created automatically; no manual page management
- No layout export or import
- Designed for 1920×1080 landscape
- Battery temperature is shown instead of SoC temperature

## v1.0 — 2026-12-07

First working build: canvas home screen, folders, app drawer, drag-to-reorder,
context menus, configurable grid, JSON layout persistence.
