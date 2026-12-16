$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
$jniLibsRoot = Join-Path $projectRoot "app\src\main\jniLibs"
$tempDir = Join-Path $env:TEMP ("tun2proxy_" + [guid]::NewGuid().ToString("N"))

Write-Host "Fetching latest tun2proxy release metadata from GitHub..." -ForegroundColor Cyan
$release = Invoke-RestMethod -Uri "https://api.github.com/repos/tun2proxy/tun2proxy/releases/latest" -Headers @{ "User-Agent" = "QuickProxy-Build" }
$asset = $release.assets | Where-Object { $_.name -match "android.*\.zip$" } | Select-Object -First 1

if (-not $asset) {
    throw "Could not find an Android libs zip asset in the latest tun2proxy release ($($release.tag_name))."
}

New-Item -ItemType Directory -Path $tempDir -Force | Out-Null
$zipPath = Join-Path $tempDir $asset.name
Write-Host "Downloading $($asset.name) ($($release.tag_name))..." -ForegroundColor Cyan
Invoke-WebRequest -Uri $asset.browser_download_url -OutFile $zipPath

$extractDir = Join-Path $tempDir "extracted"
Expand-Archive -Path $zipPath -DestinationPath $extractDir -Force

$abiMap = @{
    "arm64-v8a"               = "arm64-v8a"
    "aarch64-linux-android"   = "arm64-v8a"
    "armeabi-v7a"             = "armeabi-v7a"
    "armv7-linux-androideabi" = "armeabi-v7a"
    "x86_64"                  = "x86_64"
    "x86_64-linux-android"    = "x86_64"
    "x86"                     = "x86"
    "i686-linux-android"      = "x86"
}

$soFiles = Get-ChildItem -Path $extractDir -Recurse -Filter "libtun2proxy.so"
if (-not $soFiles) {
    throw "No libtun2proxy.so files found inside $($asset.name)."
}

foreach ($file in $soFiles) {
    $parentName = $file.Directory.Name
    $targetAbi = $abiMap[$parentName]
    if (-not $targetAbi) {
        foreach ($key in $abiMap.Keys) {
            if ($file.FullName -like "*$key*") {
                $targetAbi = $abiMap[$key]
                break
            }
        }
    }
    if ($targetAbi) {
        $destDir = Join-Path $jniLibsRoot $targetAbi
        New-Item -ItemType Directory -Path $destDir -Force | Out-Null
        Copy-Item -Path $file.FullName -Destination (Join-Path $destDir "libtun2proxy.so") -Force
        Write-Host "Installed $targetAbi/libtun2proxy.so" -ForegroundColor Green
    }
}

Remove-Item -Path $tempDir -Recurse -Force
Write-Host "Done! You can now build the APK in Android Studio or with Gradle." -ForegroundColor Green
