# One Gradle build at a time on this PC, across worktrees and sessions. Dot-source it, then:
#   if (-not (Enter-GradleTurn)) { 'QUEUE TIMEOUT: Gradle did not run'; exit 75 }
#   try { ...run Gradle... } finally { Exit-GradleTurn }
$GradleLock = Join-Path $env:TEMP 'pocket-zen-gradle.turn' # shared by every worktree and session

# Waits for the turn. False when it did not come within 100 minutes.
# The open file is the lock: Windows closes it when this process ends, however it ends, so it is never stale.
function Enter-GradleTurn {
  $deadline = (Get-Date).AddMinutes(100)
  while ($true) {
    try {
      $script:GradleTurn = [IO.File]::Open($GradleLock, 'OpenOrCreate', 'ReadWrite', 'None')
      return $true
    } catch [IO.IOException] {
      if ((Get-Date) -gt $deadline) { return $false }
      Start-Sleep 10
    }
  }
}

function Exit-GradleTurn { if ($script:GradleTurn) { $script:GradleTurn.Dispose(); $script:GradleTurn = $null } }
