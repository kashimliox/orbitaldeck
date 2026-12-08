# RP HUD Launcher — build script (Windows PowerShell, no Gradle)
#
# Requirements:
#   - JDK 17+ (JAVA_HOME, or Android Studio's bundled JBR)
#   - Android SDK with platforms;android-34 and build-tools;35.0.0
#     (set ANDROID_SDK_ROOT / ANDROID_HOME, or place the SDK next to this repo)
#
# Usage:  pwsh -NoProfile -File build.ps1
# Output: build/OrbitalDeck.apk

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot

function Find-Jdk {
    if ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\javac.exe")) { return $env:JAVA_HOME }
    $candidates = @(
        "$env:LOCALAPPDATA\Programs\Android Studio\jbr",
        "C:\Program Files\Android\Android Studio\jbr",
        "D:\Android\Android Studio\jbr"
    )
    foreach ($c in $candidates) { if (Test-Path "$c\bin\javac.exe") { return $c } }
    throw "JDK not found. Set JAVA_HOME to a JDK 17+ installation."
}

function Find-Sdk {
    if ($env:ANDROID_SDK_ROOT -and (Test-Path $env:ANDROID_SDK_ROOT)) { return $env:ANDROID_SDK_ROOT }
    if ($env:ANDROID_HOME -and (Test-Path $env:ANDROID_HOME)) { return $env:ANDROID_HOME }
    $candidates = @("$env:LOCALAPPDATA\Android\Sdk", "C:\Android\Sdk", "D:\Android\SDK")
    foreach ($c in $candidates) { if (Test-Path $c) { return $c } }
    throw "Android SDK not found. Set ANDROID_SDK_ROOT."
}

$jdk = Find-Jdk
$sdk = Find-Sdk
$bt = Join-Path $sdk "build-tools\35.0.0"
$aj = Join-Path $sdk "platforms\android-34\android.jar"
if (-not (Test-Path $aj)) { throw "android.jar not found at $aj" }
if (-not (Test-Path "$bt\aapt2.exe")) { throw "build-tools 35.0.0 not found at $bt" }

$env:JAVA_HOME = $jdk
$env:PATH = (Join-Path $jdk "bin") + ";" + $env:PATH

# Local signing key (created on first build; not committed)
$ksDir = Join-Path $root "keystore"
$ks = Join-Path $ksDir "debug.keystore"
if (-not (Test-Path $ks)) {
    New-Item -ItemType Directory -Force -Path $ksDir | Out-Null
    & (Join-Path $jdk "bin\keytool.exe") -genkeypair -v -keystore $ks `
        -storepass android -keypass android -alias androiddebugkey `
        -keyalg RSA -keysize 2048 -validity 10000 `
        -dname "CN=HUD Launcher, OU=Dev, O=Local, L=Local, ST=Local, C=CN" | Out-Null
}

Remove-Item -Recurse -Force (Join-Path $root "classes"), (Join-Path $root "build") -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path (Join-Path $root "classes"), (Join-Path $root "build\gen") | Out-Null

$res = Join-Path $root "res"
$manifest = Join-Path $root "AndroidManifest.xml"
$resZip = Join-Path $root "build\res.zip"
$baseApk = Join-Path $root "build\base.apk"
$dex = Join-Path $root "build\classes.dex"

# 1) compile resources
& "$bt\aapt2.exe" compile --dir $res -o $resZip

# 2) link resources (also generates R.java)
& "$bt\aapt2.exe" link -o $baseApk -I $aj --manifest $manifest `
    --java (Join-Path $root "build\gen") --min-sdk-version 26 --target-sdk-version 33 $resZip

# 3) compile java (app sources + generated R)
$srcs = @()
$srcs += Get-ChildItem -Recurse (Join-Path $root "src") -Filter *.java | ForEach-Object { $_.FullName }
$srcs += Get-ChildItem -Recurse (Join-Path $root "build\gen") -Filter *.java | ForEach-Object { $_.FullName }
& (Join-Path $jdk "bin\javac.exe") --release 8 -encoding UTF-8 -classpath $aj `
    -d (Join-Path $root "classes") $srcs

# 4) dex
$classes = Get-ChildItem -Recurse (Join-Path $root "classes") -Filter *.class | ForEach-Object { $_.FullName }
& "$bt\d8.bat" --release --min-api 26 --lib $aj --output (Join-Path $root "build") $classes
if (-not (Test-Path $dex)) { throw "d8 failed" }

# 5) put classes.dex into the apk
$dexApk = Join-Path $root "build\app-dex.apk"
Copy-Item $baseApk $dexApk -Force
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open($dexApk, "Update")
$entry = $zip.CreateEntry("classes.dex")
$stream = $entry.Open()
[System.IO.File]::OpenRead($dex).CopyTo($stream)
$stream.Dispose()
$zip.Dispose()

# 6) align + sign
$aligned = Join-Path $root "build\app-aligned.apk"
$out = Join-Path $root "build\OrbitalDeck.apk"
& "$bt\zipalign.exe" -f 4 $dexApk $aligned
& "$bt\apksigner.bat" sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --out $out $aligned

& "$bt\apksigner.bat" verify $out | Select-Object -First 2
Write-Output ("Built: " + $out + " (" + (Get-Item $out).Length + " bytes)")

