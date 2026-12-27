# Saturn Android Release Packaging Script
# Builds the release APK, verifies APK signing (via apksigner when available),
# generates SHA256SUMS.txt, and verifies the checksum match inside `release-assets/` (gitignored).
# Does NOT upload or publish anything.

param(
    [string]$Version = "1.0.0"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $root

$outDir = Join-Path $root "release-assets\v$Version"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

# Clear only THIS version's folder so earlier releases (e.g. v1.0.0) are never overwritten or deleted!
Get-ChildItem -LiteralPath $outDir -File -ErrorAction SilentlyContinue | Remove-Item -Force

Write-Host "Building SATURN v$Version release APK..." -ForegroundColor Cyan
.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease --console=plain
if ($LASTEXITCODE -ne 0) {
    throw "Release build failed with exit code $LASTEXITCODE"
}

$signedApk = Join-Path $root "app\build\outputs\apk\release\app-release.apk"
$unsignedApk = Join-Path $root "app\build\outputs\apk\release\app-release-unsigned.apk"

if (Test-Path -LiteralPath $signedApk) {
    $srcApk = $signedApk
    $targetName = "Saturn-v$Version-universal.apk"
    $isSigned = $true
} elseif (Test-Path -LiteralPath $unsignedApk) {
    $srcApk = $unsignedApk
    $targetName = "Saturn-v$Version-universal-unsigned.apk"
    $isSigned = $false
} else {
    throw "No release APK found under app\build\outputs\apk\release\"
}

$destApk = Join-Path $outDir $targetName
Copy-Item -Force -LiteralPath $srcApk -Destination $destApk

# Verify APK signature with Android build-tools `apksigner` when signed.
if ($isSigned) {
    $apksigner = $null
    foreach ($base in @("D:\Android\build-tools", (Join-Path $env:LOCALAPPDATA "Android\Sdk\build-tools"))) {
        if (Test-Path -LiteralPath $base) {
            $found = Get-ChildItem -LiteralPath $base -Recurse -Filter "apksigner.bat" -ErrorAction SilentlyContinue |
                Sort-Object FullName -Descending |
                Select-Object -First 1
            if ($found) {
                $apksigner = $found.FullName
                break
            }
        }
    }
    if ($apksigner) {
        Write-Host "Verifying APK signature with $apksigner..." -ForegroundColor Cyan
        & $apksigner verify --verbose --print-certs $destApk
        if ($LASTEXITCODE -ne 0) {
            throw "APK signature verification FAILED!"
        }
    } else {
        Write-Host "NOTE: apksigner.bat not found; skipped signature tool check." -ForegroundColor Yellow
    }
}

# Generate & immediately verify SHA-256 checksums.
$hash = (Get-FileHash -Algorithm SHA256 -LiteralPath $destApk).Hash.ToLower()
$sizeMb = [Math]::Round((Get-Item -LiteralPath $destApk).Length / 1MB, 2)

$sumsPath = Join-Path $outDir "SHA256SUMS.txt"
$sidecarPath = Join-Path $outDir "$targetName.sha256"
$line = "$hash  $targetName"
[System.IO.File]::WriteAllText($sumsPath, $line + "`n", (New-Object System.Text.UTF8Encoding($false)))
[System.IO.File]::WriteAllText($sidecarPath, $line + "`n", (New-Object System.Text.UTF8Encoding($false)))

# Read back and verify checksum matches disk file byte-for-byte.
$recorded = ((Get-Content -LiteralPath $sumsPath -TotalCount 1) -split '\s+')[0].Trim().ToLower()
$verifyHash = (Get-FileHash -Algorithm SHA256 -LiteralPath $destApk).Hash.ToLower()
if ($recorded -ne $verifyHash) {
    throw "SHA-256 checksum verification FAILED! Recorded=$recorded Actual=$verifyHash"
}

Write-Host ""
Write-Host "=== RELEASE ASSETS READY & VERIFIED ===" -ForegroundColor Green
Write-Host "APK:              $destApk ($sizeMb MB)"
Write-Host "Signed:           $isSigned"
Write-Host "SHA-256:          $verifyHash (VERIFIED)"
Write-Host "SHA256SUMS.txt:   $sumsPath"
Write-Host "Sidecar checksum: $sidecarPath"
if (-not $isSigned) {
    Write-Host "WARNING: This APK is UNSIGNED. Run .\scripts\setup-signing.ps1 once to create your release keystore safely outside the repo and build the signed APK." -ForegroundColor Yellow
}
