# SATURN Secure Release Keystore Setup Script
# Generates a private RSA release keystore OUTSIDE the repository, writes the gitignored
# `keystore.properties`, and optionally builds + verifies the signed v1.0.0 universal APK.
#
# Safety guarantees:
# - Never overwrites an existing keystore.
# - Never echoes, logs, or passes passwords as visible CLI arguments (`-storepass:env`).
# - Keeps the `.jks` file strictly outside the Git repository.

param(
    [string]$KeystoreDir = (Join-Path $env:USERPROFILE ".saturn-signing"),
    [string]$KeystoreFileName = "saturn-release.jks",
    [string]$KeyAlias = "saturn",
    [string]$Version = "1.0.0",
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
$keystorePath = Join-Path $KeystoreDir $KeystoreFileName
$propsPath = Join-Path $repoRoot "keystore.properties"

function Get-PlainFromSecure([Security.SecureString]$sec) {
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
    try {
        return [Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    }
}

# Safety check: ensure target directory is strictly outside the repository.
$resolvedRepo = (Resolve-Path -LiteralPath $repoRoot).Path.TrimEnd('\') + '\'
New-Item -ItemType Directory -Force -Path $KeystoreDir | Out-Null
$resolvedKeyDir = (Resolve-Path -LiteralPath $KeystoreDir).Path.TrimEnd('\') + '\'
if ($resolvedKeyDir.StartsWith($resolvedRepo, [StringComparison]::OrdinalIgnoreCase)) {
    throw "Refusing to create a keystore inside the Git repository! Choose a directory outside: $repoRoot"
}

if (Test-Path -LiteralPath $keystorePath) {
    throw "Existing keystore found at '$keystorePath'. Refusing to overwrite it. Remove or specify a different path only if you have a verified backup."
}

$keytool = (Get-Command keytool -ErrorAction SilentlyContinue).Source
if (-not $keytool) {
    throw "keytool not found on PATH. Install JDK 17+ or add its bin folder to PATH."
}

Write-Host ""
Write-Host "=== SATURN RELEASE KEYSTORE SETUP ===" -ForegroundColor Cyan
Write-Host "Keystore location (outside repo): $keystorePath"
Write-Host "Key alias:                        $KeyAlias"
Write-Host "IMPORTANT: Remember this password and back up the .jks file safely!" -ForegroundColor Yellow
Write-Host "All future SATURN updates MUST use this exact keystore to upgrade in place." -ForegroundColor Yellow
Write-Host ""

$pw1 = Read-Host -Prompt "Enter NEW keystore password (hidden, min 8 chars)" -AsSecureString
$pw2 = Read-Host -Prompt "Confirm keystore password (hidden)" -AsSecureString

$plain1 = Get-PlainFromSecure $pw1
$plain2 = Get-PlainFromSecure $pw2

if ($plain1.Length -lt 8) {
    throw "Password must be at least 8 characters long."
}
if ($plain1 -ne $plain2) {
    throw "Passwords do not match. Aborting."
}

$dname = "CN=Mayur Mahajan, O=Saturn, C=IN"

try {
    $env:SATURN_KT_STORE_PASS = $plain1
    $env:SATURN_KT_KEY_PASS = $plain1

    Write-Host "Generating RSA 2048-bit release keystore (valid 10,000 days)..." -ForegroundColor Cyan
    & $keytool -genkeypair -v `
        -keystore $keystorePath `
        -alias $KeyAlias `
        -keyalg RSA `
        -keysize 2048 `
        -validity 10000 `
        -storetype PKCS12 `
        -dname $dname `
        -storepass:env SATURN_KT_STORE_PASS `
        -keypass:env SATURN_KT_KEY_PASS

    if ($LASTEXITCODE -ne 0) {
        throw "keytool failed with exit code $LASTEXITCODE"
    }

    # Verify keystore integrity (without exposing passwords)
    & $keytool -list -keystore $keystorePath -alias $KeyAlias -storepass:env SATURN_KT_STORE_PASS | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw "Keystore verification failed!"
    }

    # Write gitignored keystore.properties using forward slashes for Java Properties compatibility.
    $storeFileForward = $keystorePath.Replace('\', '/')
    $content = @(
        "# Local release signing config (gitignored — NEVER commit this file!)"
        "storeFile=$storeFileForward"
        "storePassword=$plain1"
        "keyAlias=$KeyAlias"
        "keyPassword=$plain1"
    ) -join "`n"
    [System.IO.File]::WriteAllText($propsPath, $content + "`n", (New-Object System.Text.UTF8Encoding($false)))

    Write-Host ""
    Write-Host "Keystore created & verified at: $keystorePath" -ForegroundColor Green
    Write-Host "Written gitignored config to:   $propsPath" -ForegroundColor Green
} finally {
    Remove-Item Env:SATURN_KT_STORE_PASS -ErrorAction SilentlyContinue
    Remove-Item Env:SATURN_KT_KEY_PASS -ErrorAction SilentlyContinue
    $plain1 = $null
    $plain2 = $null
}

# Print public certificate fingerprint (safe to record publicly; contains NO private key!)
Write-Host ""
Write-Host "Back up '$keystorePath' to a safe offline/cloud vault NOW before publishing." -ForegroundColor Yellow

if (-not $SkipBuild) {
    Write-Host ""
    Write-Host "Building & verifying signed SATURN v$Version universal APK..." -ForegroundColor Cyan
    & (Join-Path $PSScriptRoot "prepare-release.ps1") -Version $Version
}
