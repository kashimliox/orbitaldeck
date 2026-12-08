# Release notes

Release bodies are **bilingual**: Simplified Chinese first, then English, always
in that order. A release with only one language is not accepted.

## Structure

Use [docs/release-notes-template.md](docs/release-notes-template.md) as the
starting point:

```markdown
## 中文

### 修复

- 中文条目

---

## English

### Fixed

- English item
```

Both halves must list the same changes; the Chinese text is not required to be a
literal translation, but no item may exist in only one language.

## Why

The project ships Chinese and English documentation, and the audience is
mixed-language. Release notes are the first thing a user reads on the Releases
page, so they follow the same rule as the READMEs.

## Publishing

1. Bump `versionCode` and `versionName` in `AndroidManifest.xml`.
2. Add the entry to `CHANGELOG.md` (also bilingual).
3. Build: `pwsh -NoProfile -File build.ps1`.
4. Write the notes to a file, then publish:

```powershell
pwsh -NoProfile -File tools/release.ps1 `
  -Tag v1.0.7 `
  -Title "OrbitalDeck 1.0.7" `
  -NotesFile docs/release-notes-1.0.7.md `
  -Apk build/OrbitalDeck.apk
```

The script creates the GitHub release and uploads the APK. It reads a GitHub
token through `git credential fill`, so no token has to be written to disk.

Notes files must be saved as **UTF-8 without BOM**; PowerShell 5 writes a BOM by
default and GitHub then renders the first heading incorrectly.