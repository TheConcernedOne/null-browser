# One Gradle build at a time on this PC, across worktrees and sessions. Dot-source it, then:
#   if (-not (Enter-GradleTurn)) { 'QUEUE TIMEOUT: Gradle did not run'; exit 75 }
#   try { ...run Gradle... } finally { Exit-GradleTurn }
$GradleLock = Join-Path $env:TEMP 'pocket-zen-gradle.lock' # shared by every worktree and session

# Waits for the turn. False when it did not come within 100 minutes.
function Enter-GradleTurn {
  $deadline = (Get-Date).AddMinutes(100)
  while ($true) {
    try {
      New-Item -ItemType Directory -Path $GradleLock -ErrorAction Stop | Out-Null
      Set-Content "$GradleLock\owner" $PID
      return $true
    } catch {
      $o = Get-Content "$GradleLock\owner" -ErrorAction SilentlyContinue
      # shortcut: a dead owner is detected by pid only, enough for one PC
      if ($o -and -not (Get-Process -Id ([int]$o) -ErrorAction SilentlyContinue)) { Remove-Item $GradleLock -Recurse -Force -Confirm:$false; continue }
      # Its owner ended between making the folder and writing its id: free it after a minute.
      $made = (Get-Item $GradleLock -ErrorAction SilentlyContinue).CreationTime
      if (-not $o -and $made -and $made -lt (Get-Date).AddMinutes(-1)) { Remove-Item $GradleLock -Recurse -Force -Confirm:$false; continue }
      if ((Get-Date) -gt $deadline) { return $false }
      Start-Sleep 10
    }
  }
}

function Exit-GradleTurn { Remove-Item $GradleLock -Recurse -Force -Confirm:$false -ErrorAction SilentlyContinue }
