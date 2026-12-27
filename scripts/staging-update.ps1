# Helper for local staging update testing via USB (adb reverse, loopback-only).
# Usage:
#   .\scripts\staging-update.ps1 -Action start
#   .\scripts\staging-update.ps1 -Action stop
#   .\scripts\staging-update.ps1 -Action cleanup

param(
    [ValidateSet("start", "stop", "cleanup")]
    [string]$Action = "start",
    [int]$Port = 8787,
    [switch]$BadSha
)

$ErrorActionPreference = "Continue"
$adb = "D:\Android\platform-tools\adb.exe"
$script = Join-Path $PSScriptRoot "staging-update-server.py"
$pidFile = Join-Path $PSScriptRoot ".staging-server.pid"

switch ($Action) {
    "start" {
        if (Test-Path -LiteralPath $pidFile) {
            $oldPid = Get-Content -LiteralPath $pidFile -ErrorAction SilentlyContinue
            if ($oldPid) { Stop-Process -Id $oldPid -Force -ErrorAction SilentlyContinue }
            Remove-Item -LiteralPath $pidFile -Force -ErrorAction SilentlyContinue
        }
        $argList = @($script, "--port", "$Port")
        if ($BadSha) { $argList += "--simulate-bad-sha" }
        $proc = Start-Process -FilePath "python" -ArgumentList $argList -PassThru -WindowStyle Minimized
        $proc.Id | Set-Content -LiteralPath $pidFile
        Start-Sleep -Milliseconds 700
        if (Test-Path -LiteralPath $adb) {
            & $adb reverse "tcp:$Port" "tcp:$Port" | Out-Null
        }
        Write-Host "Staging server running (PID $($proc.Id)) at http://127.0.0.1:$Port/repos/mayurdocs/Saturn/releases/latest" -ForegroundColor Green
        Write-Host "adb reverse tcp:$Port tcp:$Port configured." -ForegroundColor Cyan
    }
    "stop" {
        if (Test-Path -LiteralPath $pidFile) {
            $oldPid = Get-Content -LiteralPath $pidFile -ErrorAction SilentlyContinue
            if ($oldPid) { Stop-Process -Id $oldPid -Force -ErrorAction SilentlyContinue }
            Remove-Item -LiteralPath $pidFile -Force -ErrorAction SilentlyContinue
        }
        if (Test-Path -LiteralPath $adb) {
            & $adb reverse --remove "tcp:$Port" 2>$null | Out-Null
        }
        Write-Host "Staging server stopped and adb reverse removed." -ForegroundColor Green
    }
    "cleanup" {
        & $PSCommandPath -Action stop -Port $Port
        $stagingDir = Join-Path (Split-Path -Parent $PSScriptRoot) "release-assets\staging"
        if (Test-Path -LiteralPath $stagingDir) {
            Remove-Item -Recurse -Force -LiteralPath $stagingDir
            Write-Host "Removed temporary directory: $stagingDir" -ForegroundColor Green
        }
        Write-Host "Production v1.0.0 and v1.0.1 assets left untouched." -ForegroundColor Cyan
    }
}
