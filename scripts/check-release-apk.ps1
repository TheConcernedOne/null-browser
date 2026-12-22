# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at https://mozilla.org/MPL/2.0/.

<#
.SYNOPSIS
  Refuse a release APK that is not signed with the release key (BUG-030). Run it on the exact file you upload, before tagging.
.EXAMPLE
  .\scripts\check-release-apk.ps1 app\build\outputs\apk\geckoview\release\pocket-zen-v1.0.0.apk
.PARAMETER Sdk
  Android SDK folder, if it is neither in ANDROID_HOME nor in the default place (use the sdk.dir of local.properties).
#>
param([Parameter(Mandatory)][string]$Apk, [string]$Sdk)
$ErrorActionPreference = 'Stop'
$expected = '6ecf6d3b0640b11b4aa64568164db025bf7ad10a46a4e7b371d26a2abce04d9a'
if (-not $Sdk) { $Sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' } }
$jar = Get-ChildItem (Join-Path $Sdk 'build-tools/*/lib/apksigner.jar') -ErrorAction SilentlyContinue | Sort-Object FullName | Select-Object -Last 1
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }
if (-not $jar) { [Console]::Error.WriteLine('apksigner not found in the Android SDK; pass its folder with -Sdk'); exit 1 }
$ErrorActionPreference = 'Continue'
$out = & $java -jar $jar.FullName verify --print-certs $Apk
if ($LASTEXITCODE -ne 0) { [Console]::Error.WriteLine("$Apk does not verify"); exit 1 }
$found = @([regex]::Matches(($out -join "`n"), 'certificate SHA-256 digest: ([0-9a-f]{64})') | ForEach-Object { $_.Groups[1].Value } | Select-Object -Unique)
if ($found.Count -ne 1 -or $found[0] -ne $expected) {
  [Console]::Error.WriteLine("wrong signing key: $($found -join ', '). Nobody could update to this APK in place."); exit 1
}
"OK: $Apk is signed with the release key"
exit 0
