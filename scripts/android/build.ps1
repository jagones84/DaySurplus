<#
.SYNOPSIS
    Build the DaySurplus Android app with a JDK 17 toolchain.

.DESCRIPTION
    AGP 8.x requires JDK 17+. This machine's default `java` on PATH is JDK 8, so
    the build must run with an explicit JAVA_HOME. The script resolves a JDK 17
    installation from -JavaHome, then $env:JAVA_HOME, then the known local
    install, and fails loudly if none of them is a JDK 17.

.PARAMETER Variant
    Build variant: debug or release.

.PARAMETER JavaHome
    Explicit JDK 17 home directory.

.PARAMETER Clean
    Run `clean` before assembling.

.PARAMETER Test
    Also run the JVM unit tests for the selected variant.

.EXAMPLE
    ./build.ps1 -Variant debug
#>
[CmdletBinding()]
param(
    [ValidateSet('debug', 'release')][string]$Variant = 'debug',
    [string]$JavaHome = '',
    [switch]$Clean,
    [switch]$Test
)

$ErrorActionPreference = 'Stop'

function Test-Jdk17 {
    param([string]$JdkHome)
    if ([string]::IsNullOrWhiteSpace($JdkHome)) { return $false }
    return Test-Path (Join-Path $JdkHome 'bin\java.exe')
}

$candidates = @($JavaHome, $env:JAVA_HOME, 'C:\Tools\jdk17\jdk-17.0.12+7')
$resolved = $candidates | Where-Object { Test-Jdk17 -JdkHome $_ } | Select-Object -First 1

if (-not $resolved) {
    throw 'No JDK 17 found. Pass -JavaHome <path> or set JAVA_HOME.'
}

$env:JAVA_HOME = $resolved
$env:PATH = (Join-Path $resolved 'bin') + ';' + $env:PATH
Write-Host "JAVA_HOME = $resolved"
& java -version

$tasks = @()
if ($Clean) { $tasks += 'clean' }
$tasks += "assemble$($Variant.Substring(0, 1).ToUpper() + $Variant.Substring(1))"
if ($Test) { $tasks += "test$($Variant.Substring(0, 1).ToUpper() + $Variant.Substring(1))UnitTest" }

Write-Host "Running: gradlew $($tasks -join ' ')"
& (Join-Path $PSScriptRoot '..\..\gradlew.bat') @tasks --console=plain
exit $LASTEXITCODE
