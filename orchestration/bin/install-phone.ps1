<#
.SYNOPSIS
  Install a Pocket Zen APK on the phone with `adb install -r`, then precompile it.

  Debuggable (debug) builds are not compiled at install; they run from the APK and every process,
  including each Gecko content process, then spends ~2 s in createAppContext. A new-tab search starts
  two content processes, so an uncompiled debug build takes ~4 s to show results instead of ~1 s
  (BUGLOG BUG-023, DECISIONS 2026-12-15). Never uninstalls; a failed install leaves the old app as is.

.EXAMPLE
  .\orchestration\bin\install-phone.ps1                       # debug APK of this checkout
  .\orchestration\bin\install-phone.ps1 -Apk app\build\outputs\apk\geckoview\release\pocket-zen-vX.Y.Z.apk
  .\orchestration\bin\install-phone.ps1 -Serial <ip>:<port>
  .\orchestration\bin\install-phone.ps1 -Apk <test copy apk> -Package app.zen.browser.test
#>
[CmdletBinding()]
param(
  [string]$Apk,
  [string]$Serial,
  # The side-by-side test copy is app.zen.browser.test; pass its APK with -Apk.
  [string]$Package = 'app.zen.browser'
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
if (-not $Apk) { $Apk = Join-Path $root 'app\build\outputs\apk\geckoview\debug\app-geckoview-debug.apk' }
if (-not (Test-Path $Apk)) { throw "APK not found: $Apk" }
$adb = @(); if ($Serial) { $adb = @('-s', $Serial) }

Write-Host "== install -r $Apk (accept the 'Install via USB' prompt on a Xiaomi phone)"
# PowerShell 5.1 turns native stderr into errors; keep going so a failure is reported, not thrown.
$ErrorActionPreference = 'Continue'
$out = & adb @adb install -r $Apk 2>&1 | Out-String
Write-Host $out.Trim()
if ($out -notmatch 'Success') { Write-Host '== install failed; nothing compiled'; exit 1 }

Write-Host "== compile -m speed -f $Package"
& adb @adb shell cmd package compile -m speed -f $Package

& adb @adb shell "dumpsys package $Package | grep -E 'firstInstallTime|lastUpdateTime'"
Write-Host '== dexopt status (expect speed or verify, not run-from-apk):'
& adb @adb shell "dumpsys package dexopt | grep -A3 '\[$Package\]' | grep status"
