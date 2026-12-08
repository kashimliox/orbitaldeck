# Publish a GitHub release with a bilingual body and the built APK.
#
#   pwsh -NoProfile -File tools/release.ps1 -Tag v1.0.7 `
#        -Title "OrbitalDeck 1.0.7" -NotesFile docs/release-notes-1.0.7.md
#
# The token is read from the git credential helper; nothing is written to disk.
# The notes file must be UTF-8 without BOM (see docs/RELEASING.md).

param(
    [Parameter(Mandatory = $true)][string]$Tag,
    [Parameter(Mandatory = $true)][string]$Title,
    [Parameter(Mandatory = $true)][string]$NotesFile,
    [string]$Apk = "build/OrbitalDeck.apk",
    [string]$Repo = "kashimliox/orbitaldeck"
)

$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
$notesPath = if ([System.IO.Path]::IsPathRooted($NotesFile)) { $NotesFile } else { Join-Path $root $NotesFile }
$apkPath = if ([System.IO.Path]::IsPathRooted($Apk)) { $Apk } else { Join-Path $root $Apk }

if (-not (Test-Path $notesPath)) { throw "notes file not found: $notesPath" }
if (-not (Test-Path $apkPath)) { throw "apk not found: $apkPath" }

$utf8 = New-Object System.Text.UTF8Encoding($false)
$body = [System.IO.File]::ReadAllText($notesPath, $utf8)
if ($body.Contains([char]0xFEFF)) { $body = $body.TrimStart([char]0xFEFF) }
if ($body -notmatch "##\s*中文" -or $body -notmatch "##\s*English") {
    throw "release notes must contain both '## 中文' and '## English' sections"
}

# token from the credential helper
$env:GCM_INTERACTIVE = "never"
$cred = ("protocol=https`nhost=github.com`n`n" | git credential fill) -split "`r?`n"
$token = (($cred | Where-Object { $_ -like "password=*" }) -replace "password=", "").Trim()
if (-not $token) { throw "no GitHub credential available via git credential fill" }

$archive = Join-Path $root "build/release-$Tag.zip"
$payload = @{ tag_name = $Tag; name = $Title; body = $body; draft = $false; prerelease = $false }
$jsonPath = Join-Path $root "build/release-$Tag.json"
[System.IO.File]::WriteAllText($jsonPath, ($payload | ConvertTo-Json -Depth 3), $utf8)

$respPath = Join-Path $root "build/release-$Tag.response.json"
$code = curl.exe -k -sS -L -o $respPath -w "%{http_code}" -X POST `
    -H "Authorization: Bearer $token" `
    -H "Accept: application/vnd.github+json" `
    -H "Content-Type: application/json; charset=utf-8" `
    --data-binary "@$jsonPath" `
    "https://api.github.com/repos/$Repo/releases"
if ($code -ne "201") {
    Get-Content $respPath | Select-Object -First 5
    throw "release creation failed (HTTP $code)"
}

$rel = Get-Content $respPath -Raw | ConvertFrom-Json
Write-Output "release created: $($rel.html_url)"

$upload = ($rel.upload_url -replace '\{\?name,label\}', '') + "?name=" + (Split-Path $apkPath -Leaf)
$assetResp = Join-Path $root "build/release-$Tag.asset.json"
$code = curl.exe -k -sS -L -o $assetResp -w "%{http_code}" -X POST `
    -H "Authorization: Bearer $token" `
    -H "Accept: application/vnd.github+json" `
    -H "Content-Type: application/octet-stream" `
    --data-binary "@$apkPath" $upload
if ($code -ne "201") {
    Get-Content $assetResp | Select-Object -First 5
    throw "asset upload failed (HTTP $code)"
}

$asset = Get-Content $assetResp -Raw | ConvertFrom-Json
Write-Output "asset uploaded: $($asset.browser_download_url) ($($asset.size) bytes, $($asset.digest))"
