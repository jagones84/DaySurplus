<#
.SYNOPSIS
    Launch an installed Android app over ADB and capture verifiable runtime evidence.

.DESCRIPTION
    Implements the OxygenOS-safe launch sequence (wake -> dismiss keyguard -> start
    activity -> verify focus) and captures a screenshot plus a filtered logcat,
    so a build can be validated by evidence instead of by "BUILD SUCCESSFUL".

    Binary capture is delegated to cmd.exe because PowerShell redirection writes
    UTF-16 and corrupts PNG output.

.PARAMETER Serial
    ADB device serial. Discover it with: adb devices -l

.PARAMETER Package
    Installed application id, e.g. com.daysurp.app

.PARAMETER Activity
    Launcher activity name, e.g. .MainActivity

.PARAMETER OutDir
    Directory that receives the screenshot and logcat output.

.EXAMPLE
    ./verify-app.ps1 -Serial oneplus-15r:5555 -Package com.daysurp.app
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$Serial,
    [string]$Package = 'com.daysurp.app',
    [string]$Activity = '.MainActivity',
    [string]$OutDir = 'artifacts'
)

$ErrorActionPreference = 'Stop'

$adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
if (-not (Test-Path $adb)) { throw "adb not found at $adb" }

if (-not (Test-Path $OutDir)) { New-Item -ItemType Directory -Path $OutDir | Out-Null }

$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$shot = Join-Path $OutDir "screen-$stamp.png"
$logFile = Join-Path $OutDir "logcat-$stamp.txt"

function Invoke-Adb {
    param([Parameter(Mandatory = $true)][string[]]$Arguments)
    & $adb -s $Serial @Arguments
}

Write-Host "== 1. Wake display and keep it on =="
Invoke-Adb -Arguments @('shell', 'input', 'keyevent', '224') | Out-Null
Invoke-Adb -Arguments @('shell', 'svc', 'power', 'stayon', 'true') | Out-Null
Invoke-Adb -Arguments @('shell', 'wm', 'dismiss-keyguard') | Out-Null
Start-Sleep -Seconds 1

Write-Host "== 2. Start $Package/$Activity =="
$start = Invoke-Adb -Arguments @('shell', 'am', 'start', '-W', '-n', "$Package/$Activity") | Out-String
Write-Host $start.Trim()
Start-Sleep -Seconds 4

Write-Host "== 3. Focused window =="
$focus = (Invoke-Adb -Arguments @('shell', 'dumpsys', 'window') | Select-String -Pattern 'mCurrentFocus|mFocusedApp' | Out-String).Trim()
Write-Host $focus

Write-Host "== 4. Screenshot -> $shot =="
# cmd /c keeps the PNG binary intact (PowerShell ">" would emit UTF-16).
cmd.exe /c "`"$adb`" -s $Serial exec-out screencap -p > `"$shot`""
$size = (Get-Item $shot).Length
Write-Host ("screenshot bytes: {0}" -f $size)

Write-Host "== 5. Recent errors / crashes =="
$crash = (Invoke-Adb -Arguments @('logcat', '-d', '-t', '400') | Select-String -Pattern "$Package|FATAL EXCEPTION|AndroidRuntime" | Out-String).Trim()
if ([string]::IsNullOrWhiteSpace($crash)) {
    Write-Host 'no log lines matched the package or a crash pattern'
} else {
    Write-Host $crash
}
$crash | Set-Content -Path $logFile -Encoding UTF8

if ($focus -match [regex]::Escape($Package)) {
    Write-Host "RESULT: app is focused OK"
} else {
    Write-Host "RESULT: WARNING - $Package is not the focused window"
}
if ($size -lt 30000) {
    Write-Host 'RESULT: WARNING - screenshot smaller than 30 KB, likely a cached black framebuffer'
}
