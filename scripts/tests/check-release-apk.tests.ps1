# Self-check for scripts/check-release-apk.ps1 (BUG-030). A fake `java` stands in for apksigner; exits 1 on the first wrong exit code.
$ErrorActionPreference = 'Stop'
$script = Join-Path $PSScriptRoot '../check-release-apk.ps1'
$sdk = Join-Path ([IO.Path]::GetTempPath()) "apk-check-$PID"
$lib = Join-Path $sdk 'build-tools/36.0.0/lib'
$release = '6ecf6d3b0640b11b4aa64568164db025bf7ad10a46a4e7b371d26a2abce04d9a'
$old = $env:JAVA_HOME
$env:JAVA_HOME = $null
function java { $global:LASTEXITCODE = $fakeCode; $fakeOut }
function Check([string]$name, [int]$want, [int]$fakeCode, [string[]]$fakeOut, [string]$folder = $sdk) {
  & $script 'x.apk' -Sdk $folder | Out-Null
  if ($LASTEXITCODE -ne $want) { throw "FAIL: $name -> exit $LASTEXITCODE" }
}
$cert = 'Signer #1 certificate SHA-256 digest: '
try {
  New-Item -ItemType Directory -Force $lib | Out-Null
  New-Item -ItemType File (Join-Path $lib 'apksigner.jar') | Out-Null
  Check 'release key' 0 0 @("$cert$release")
  Check 'other key' 1 0 @("$cert$('a' * 64)")
  Check 'release key plus another' 1 0 @("$cert$release", "$cert$('a' * 64)")
  Check 'no certificate in the output' 1 0 @('Verifies')
  Check 'does not verify' 1 1 @("$cert$release")
  Check 'no apksigner in the SDK' 1 0 @("$cert$release") (Join-Path $sdk 'missing')
} finally {
  $env:JAVA_HOME = $old
  Remove-Item -Recurse -Force $sdk
}
Write-Output 'check-release-apk: 6 checks passed'
exit 0
