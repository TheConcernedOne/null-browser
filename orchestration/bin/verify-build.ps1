<#
.SYNOPSIS
  Run a Gradle build/verification and print a compact, evidence-friendly summary.
  Full log goes to orchestration/runs/build-<timestamp>.log (gitignored).

.EXAMPLE
  .\orchestration\bin\verify-build.ps1                          # :app:assembleGeckoviewDebug
  .\orchestration\bin\verify-build.ps1 -Tasks ':app:kaptGeckoviewDebugKotlin' -ExtraArgs '--stacktrace'
  .\orchestration\bin\verify-build.ps1 -Tasks ':app:testGeckoviewDebugUnitTest'
  .\orchestration\bin\verify-build.ps1 -Tasks ':app:assembleGeckoviewRelease' -Fast
    # -Fast: Gradle --profile (timings in app/build/reports/profile) and, for a release
    # assemble, skips lint-vital (build-only check; same APK, R8 and cold start).
#>
[CmdletBinding()]
param(
  [string[]]$Tasks = @(':app:assembleGeckoviewDebug'),
  [string[]]$ExtraArgs = @(),
  [int]$Tail = 40,
  [switch]$Fast
)
if ($Fast) {
  $ExtraArgs += '--profile'
  if ($Tasks -contains ':app:assembleGeckoviewRelease') {
    $ExtraArgs += @('-x', 'lintVitalGeckoviewRelease', '-x', 'lintVitalReportGeckoviewRelease')
  }
}
$ErrorActionPreference = 'Continue'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$runs = Join-Path $root 'orchestration\runs'
New-Item -ItemType Directory -Force $runs | Out-Null
$log = Join-Path $runs ("build-{0}.log" -f (Get-Date -Format 'yyyyMMdd-HHmmss'))

. (Join-Path $PSScriptRoot 'gradle-lock.ps1') # the same queue as gradle-turn.ps1: two builds at once run out of memory
if (-not (Enter-GradleTurn)) { 'QUEUE TIMEOUT: Gradle did not run'; exit 75 }
Push-Location $root
try {
  $sw = [Diagnostics.Stopwatch]::StartNew()
  # cd explicitly (Push-Location doesn't set the process cwd) and call gradlew by path:
  # with NoDefaultCurrentDirectoryInExePath=1, cmd won't run a bare 'gradlew.bat' from the cwd.
  & cmd.exe /c "cd /d `"$root`" && `"$root\gradlew.bat`" $($Tasks -join ' ') $($ExtraArgs -join ' ') --console=plain > `"$log`" 2>&1"
  $code = $LASTEXITCODE
  $sw.Stop()
} finally { Pop-Location; Exit-GradleTurn }

$lines = Get-Content $log
# gradlew.bat:70-76 falls through :end into :fail, so it always exits 1 (BUG-002).
# Trust Gradle's own verdict line instead of the wrapper's exit code.
$rawCode = $code
if ($lines -match '^BUILD SUCCESSFUL') { $code = 0 } elseif ($lines -match '^BUILD FAILED') { $code = 1 }
if ($rawCode -ne $code) { "== note: gradlew.bat exit $rawCode overridden by BUILD line -> $code" }
$signal = $lines | Select-String -Pattern '^e: |error:|\[ERROR\]|FAILURE:|What went wrong|BUILD (SUCCESSFUL|FAILED)|NonExistentClass' |
  Select-Object -First 40 | ForEach-Object { "L$($_.LineNumber): $($_.Line.Trim())" }

"== verify-build: $($Tasks -join ' ') -> exit $code in $([math]::Round($sw.Elapsed.TotalSeconds))s"
"== log: $($log.Substring($root.Length + 1))"
"== key lines:"; $signal
"== tail:"; $lines | Select-Object -Last $Tail
exit $code
