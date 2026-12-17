<#
.SYNOPSIS
  Install a Zen APK on the phone with `adb install -r`, then precompile it.

  Debuggable (debug) builds are not compiled at install; they run from the APK and every process,
  including each Gecko content process, then spends ~2 s in createAppContext. A new-tab search starts
  two content processes, so an uncompiled debug build takes ~4 s to show results instead of ~1 s
  (BUGLOG BUG-023, DECISIONS 2026-12-15). Never uninstalls; a failed install leaves the old app as is.

.EXAMPLE
  .\orchestration\bin\install-phone.ps1                       # debug APK of this checkout
  .\orchestration\bin\install-phone.ps1 -Apk app\build\outputs\apk\geckoview\release\app-geckoview-release.apk
  .\orchestration\bin\install-phone.ps1 -Serial 192.168.100.28:45279
#>
[CmdletBinding()]
param(
  [string]$Apk,
  [string]$Serial
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
if (-not $Apk) { $Apk = Join-Path $root 'app\build\outputs\apk\geckoview\debug\app-geckoview-debug.apk' }
if (-not (Test-Path $Apk)) { throw "APK not found: $Apk" }
$adb = @(); if ($Serial) { $adb = @('-s', $Serial) }
$pkg = 'app.zen.browser'

Write-Host "== install -r $Apk (accept the 'Install via USB' prompt on a Xiaomi phone)"
# PowerShell 5.1 turns native stderr into errors; keep going so a failure is reported, not thrown.
$ErrorActionPreference = 'Continue'
$out = & adb @adb install -r $Apk 2>&1 | Out-String
Write-Host $out.Trim()
if ($out -notmatch 'Success') { Write-Host '== install failed; nothing compiled'; exit 1 }

Write-Host "== compile -m speed -f $pkg"
& adb @adb shell cmd package compile -m speed -f $pkg

& adb @adb shell "dumpsys package $pkg | grep -E 'firstInstallTime|lastUpdateTime'"
Write-Host '== dexopt status (expect speed or verify, not run-from-apk):'
& adb @adb shell "dumpsys package dexopt | grep -A3 '\[$pkg\]' | grep status"
