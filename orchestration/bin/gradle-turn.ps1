# Runs Gradle in one worktree at a time. Usage: gradle-turn.ps1 -Dir <worktree> -Log <file> -GradleArgs ':app:task','--tests','x.*'
param([Parameter(Mandatory)][string]$Dir,[Parameter(Mandatory)][string]$Log,[Parameter(Mandatory)][string[]]$GradleArgs)
$lock = Join-Path $env:TEMP 'pocket-zen-gradle.lock' # shared by every worktree and session
$deadline = (Get-Date).AddMinutes(100)
while ($true) {
  try { New-Item -ItemType Directory -Path $lock -ErrorAction Stop | Out-Null; break } catch {
    $o = Get-Content "$lock\owner" -ErrorAction SilentlyContinue
    # shortcut: a dead owner is detected by pid only, enough for one PC
    if ($o -and -not (Get-Process -Id ([int]$o) -ErrorAction SilentlyContinue)) { Remove-Item $lock -Recurse -Force -Confirm:$false; continue }
    if ((Get-Date) -gt $deadline) { Write-Output 'QUEUE TIMEOUT: Gradle did not run'; exit 75 }
    Start-Sleep 10
  }
}
$code = 1
try {
  Set-Content "$lock\owner" $PID
  if (-not $env:JAVA_HOME -or $env:JAVA_HOME -notmatch 'jdk-21') { $env:JAVA_HOME = Join-Path $env:USERPROFILE '.jdks\jdk-21.0.13.1+2' }
  # Robolectric fails when user.home has a space (AGENTS.md); C:\zenh is the owner's existing junction
  if (-not $env:JAVA_TOOL_OPTIONS) { $env:JAVA_TOOL_OPTIONS = '-Duser.home=C:\zenh' }
  Push-Location $Dir
  & "$Dir\gradlew.bat" @GradleArgs --no-daemon --max-workers=1 --console=plain *> $Log
  $code = $LASTEXITCODE
} finally { Pop-Location -ErrorAction SilentlyContinue; Remove-Item $lock -Recurse -Force -Confirm:$false -ErrorAction SilentlyContinue }
Get-Content $Log -Tail 25
"EXIT $code"
exit $code
