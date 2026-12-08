# Contributing to OrbitalDeck

## Scope

OrbitalDeck is a Canvas-rendered home screen for Android handhelds. Changes are
expected to preserve the following constraints:

- **No third-party runtime dependencies.** Framework APIs only. No AppCompat,
  no Kotlin runtime, no image-loading libraries.
- **No Gradle.** The build pipeline in `build.ps1` must remain sufficient to
  produce a signed APK.
- **Single design space.** Layout is authored against a 1920×1080 canvas and
  scaled by `width / 1920`. New UI must follow the same approach.
- **No network access at runtime.** The launcher must function fully offline.

## Getting started

1. Install a JDK 17+ and an Android SDK with `platforms;android-34` and
   `build-tools;35.0.0`.
2. Build:

   ```powershell
   pwsh -NoProfile -File build.ps1
   ```

3. Install on a device or emulator (API 26+):

   ```bash
   adb install -r build/OrbitalDeck.apk
   adb shell cmd package set-home-activity com.rphud.launcher/.HomeActivity
   ```

## Code style

- Java 8 language level (`--release 8`).
- Four-space indentation, braces on the same line.
- Prefer explicit imports; avoid wildcard imports.
- Keep classes focused: rendering in `HomeView`, data and persistence in `Core`,
  platform integration in the `*Activity` classes.

## Submitting changes

1. Fork the repository and create a topic branch.
2. Keep commits focused; describe the user-visible change in the message.
3. Verify on a device: install, set as home, exercise the affected gesture or
   screen, and confirm the launcher survives a process restart
   (`adb shell am force-stop com.rphud.launcher`).
4. Include a screenshot or a short description of the visual result for any
   change that affects rendering.
5. Open a pull request describing the problem and the approach.

## Release notes

Release bodies must be bilingual (Simplified Chinese first, then English) and
list the same changes in both halves. See [docs/RELEASING.md](docs/RELEASING.md)
for the template and the publishing script.

## Reporting issues

Include the following where applicable:

- Device model, Android version and display resolution
- Steps to reproduce
- `adb logcat -d | grep -E "com.rphud.launcher|FATAL"` output
- A screenshot for visual defects
