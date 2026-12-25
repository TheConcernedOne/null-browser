# Runs Gradle in one worktree at a time. Usage: gradle-turn.ps1 -Dir <worktree> -Log <file> -GradleArgs ':app:task','--tests','x.*'
param([Parameter(Mandatory)][string]$Dir,[Parameter(Mandatory)][string]$Log,[Parameter(Mandatory)][string[]]$GradleArgs)
. (Join-Path $PSScriptRoot 'gradle-lock.ps1')
if (-not (Enter-GradleTurn)) { 'QUEUE TIMEOUT: Gradle did not run'; exit 75 }
$code = 1
try {
  if (-not $env:JAVA_HOME -or $env:JAVA_HOME -notmatch 'jdk-21') { $env:JAVA_HOME = Join-Path $env:USERPROFILE '.jdks\jdk-21.0.13.1+2' }
  # Robolectric fails when user.home has a space (AGENTS.md); C:\zenh is the owner's existing junction
  if (-not $env:JAVA_TOOL_OPTIONS) { $env:JAVA_TOOL_OPTIONS = '-Duser.home=C:\zenh' }
  Push-Location $Dir
  & "$Dir\gradlew.bat" @GradleArgs --no-daemon --max-workers=1 --console=plain *> $Log
  $code = $LASTEXITCODE
} finally { Pop-Location -ErrorAction SilentlyContinue; Exit-GradleTurn }
Get-Content $Log -Tail 25
"EXIT $code"
exit $code
