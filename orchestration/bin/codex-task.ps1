<#
.SYNOPSIS
  Delegate one task to the Codex CLI (`codex exec`) using the existing ChatGPT login.

.DESCRIPTION
  Claude Code (orchestrator) -> Codex (specialist). Writes per-run artifacts to
  orchestration/runs/<timestamp>-<name>/ : brief.md, events.jsonl, stderr.txt, result.json, meta.json
  and appends a line to orchestration/RUNS.md.

  Safety:
    * Sandbox is read-only unless -Sandbox workspace-write is given. danger-full-access and all
      --dangerously-* / --approve-for-me flags are never passed.
    * Requires `codex login status` to report ChatGPT auth; OPENAI_API_KEY / CODEX_API_KEY are removed
      from the child environment so no API billing can occur.
    * Read-only runs compare `git status --porcelain` before/after and fail (exit 5) on any change.

  Exit codes: 0 ok | 1 bad arguments | 2 auth | 3 binary not found | 4 codex error/timeout/bad result | 5 integrity violation

.EXAMPLE
  .\orchestration\bin\codex-task.ps1 -Brief orchestration\tasks\001-foo.md -Name foo
  .\orchestration\bin\codex-task.ps1 -Resume <thread_id> -Prompt "Follow-up question"
  .\orchestration\bin\codex-task.ps1 -Brief task.md -Sandbox workspace-write -Worktree
#>
[CmdletBinding()]
param(
  [string]$Brief,
  [string]$Prompt,
  [ValidateSet('read-only', 'workspace-write')]
  [string]$Sandbox = 'read-only',
  [switch]$Worktree,
  [string]$Resume,
  [string]$Name = 'task',
  [string]$Model,
  [int]$TimeoutMinutes = 30,
  [switch]$NoLog   # skip the RUNS.md line (audit.ps1: an audit must not dirty the tree)
)

# 'Continue': in Windows PowerShell 5.1, 'Stop' turns any native stderr line into a terminating error.
# Every failure path below exits explicitly instead.
$ErrorActionPreference = 'Continue'
$ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$OrchDir     = Join-Path $ProjectRoot 'orchestration'
$SchemaPath  = Join-Path $OrchDir 'schemas\result.schema.json'

function Fail([int]$code, [string]$msg) { [Console]::Error.WriteLine("codex-task: $msg"); exit $code }

# ---------- arguments ----------
if (-not $Brief -and -not $Prompt) { Fail 1 'give -Brief <file.md> or -Prompt <text>' }
if ($Brief -and $Prompt)           { Fail 1 'give only one of -Brief / -Prompt' }
if ($Worktree -and $Sandbox -ne 'workspace-write') { Fail 1 '-Worktree requires -Sandbox workspace-write' }
if ($Worktree -and $Resume)        { Fail 1 '-Worktree cannot be combined with -Resume' }
if ($Name -notmatch '^[A-Za-z0-9._-]{1,60}$') { Fail 1 '-Name must match [A-Za-z0-9._-]{1,60}' }
$taskText = if ($Brief) {
  $bp = if ([IO.Path]::IsPathRooted($Brief)) { $Brief } else { Join-Path (Get-Location) $Brief }
  if (-not (Test-Path $bp)) { Fail 1 "brief not found: $Brief" }
  [IO.File]::ReadAllText((Resolve-Path $bp).Path)
} else { $Prompt }

# ---------- binary resolution ----------
function Test-Codex([string]$p) {
  if (-not $p -or -not (Test-Path $p)) { return $null }
  try { $v = & $p --version 2>$null; if ($LASTEXITCODE -eq 0 -and $v -match 'codex') { return ($v | Select-Object -First 1) } } catch {}
  return $null
}
$candidates = @()
if ($env:CODEX_EXE) { $candidates += $env:CODEX_EXE }
$appBin = Join-Path $env:LOCALAPPDATA 'OpenAI\Codex\bin'
if (Test-Path $appBin) {
  $candidates += Get-ChildItem $appBin -Directory | Sort-Object LastWriteTime -Descending |
    ForEach-Object { Join-Path $_.FullName 'codex.exe' }
}
$candidates += Join-Path $env:USERPROFILE '.codex\plugins\.plugin-appserver\codex.exe'
# npm install: the real exe behind the codex.cmd shim
$candidates += Get-ChildItem (Join-Path $env:APPDATA 'npm\node_modules\@openai\codex\node_modules\@openai\codex-win32-*\vendor\*\bin\codex.exe') -ErrorAction SilentlyContinue |
  ForEach-Object { $_.FullName }
$CodexExe = $null; $CodexVersion = $null
foreach ($c in $candidates) { $v = Test-Codex $c; if ($v) { $CodexExe = $c; $CodexVersion = $v; break } }
if (-not $CodexExe) { Fail 3 'no working codex.exe found (set CODEX_EXE, or open the Codex desktop app once)' }

# ---------- auth guard (subscription only) ----------
$authLine = ((& $CodexExe login status 2>&1 | ForEach-Object { "$_" }) -join "`n").Trim()
if ($authLine -notmatch 'ChatGPT') { Fail 2 "Codex is not using ChatGPT login (status: '$($authLine -split "`n" | Select-Object -First 1)'). Run the Codex app/`codex login` yourself." }

# ---------- run directory ----------
$stamp  = Get-Date -Format 'yyyyMMdd-HHmmss'
$RunDir = Join-Path $OrchDir "runs\$stamp-$Name"
New-Item -ItemType Directory -Force $RunDir | Out-Null
$utf8 = New-Object System.Text.UTF8Encoding($false)
[IO.File]::WriteAllText((Join-Path $RunDir 'brief.md'), $taskText, $utf8)
$ResultPath = Join-Path $RunDir 'result.json'
$EventsPath = Join-Path $RunDir 'events.jsonl'

# ---------- integrity snapshot ----------
$isGit = $false
try { $null = git -C $ProjectRoot rev-parse --is-inside-work-tree 2>$null; $isGit = ($LASTEXITCODE -eq 0) } catch {}
function Get-TreeState { if ($isGit) { (git -C $ProjectRoot status --porcelain --untracked-files=all 2>$null) -join "`n" } else { '' } }
$before = Get-TreeState

# ---------- build argument list ----------
function Q([string]$s) { if ($s -match '[\s"]') { '"' + ($s -replace '"', '\"') + '"' } else { $s } }
$a = @('exec')
if ($Resume) {
  $a += @('resume', (Q $Resume))
  $a += @('-c', (Q "sandbox_mode=`"$Sandbox`""))
} else {
  $a += @('-s', $Sandbox, '-C', (Q $ProjectRoot))
  if ($Worktree) { $a += '--worktree' }
}
$a += @('--json', '--output-schema', (Q $SchemaPath), '-o', (Q $ResultPath))
if (-not $isGit) { $a += '--skip-git-repo-check' }
if ($Model) { $a += @('-m', (Q $Model)) }
$a += '-'   # prompt from stdin
$argString = $a -join ' '
if ($argString -match 'dangerously|approve-for-me|danger-full-access') { Fail 1 'refusing unsafe flags' }

# ---------- launch ----------
$psi = New-Object System.Diagnostics.ProcessStartInfo
$psi.FileName = $CodexExe
$psi.Arguments = $argString
$psi.WorkingDirectory = $ProjectRoot
$psi.UseShellExecute = $false
$psi.RedirectStandardInput = $true
$psi.RedirectStandardOutput = $true
$psi.RedirectStandardError = $true
$psi.StandardOutputEncoding = $utf8
$psi.StandardErrorEncoding = $utf8
foreach ($k in @('OPENAI_API_KEY', 'CODEX_API_KEY', 'OPENAI_BASE_URL')) { if ($psi.EnvironmentVariables.ContainsKey($k)) { $psi.EnvironmentVariables.Remove($k) } }

$sw = [Diagnostics.Stopwatch]::StartNew()
$p = [Diagnostics.Process]::Start($psi)
$outTask = $p.StandardOutput.ReadToEndAsync()
$errTask = $p.StandardError.ReadToEndAsync()
$stdin = New-Object IO.StreamWriter($p.StandardInput.BaseStream, $utf8)
$stdin.Write($taskText); $stdin.Close()
$timedOut = -not $p.WaitForExit($TimeoutMinutes * 60 * 1000)
if ($timedOut) { try { $p.Kill() } catch {}; $p.WaitForExit() }
$sw.Stop()
$stdout = $outTask.Result; $stderr = $errTask.Result
[IO.File]::WriteAllText($EventsPath, $stdout, $utf8)
[IO.File]::WriteAllText((Join-Path $RunDir 'stderr.txt'), $stderr, $utf8)
$exitCode = if ($timedOut) { -1 } else { $p.ExitCode }

# ---------- parse events ----------
$threadId = $null; $usage = $null; $errors = @(); $lastMessage = $null; $commands = 0
foreach ($line in ($stdout -split "`r?`n")) {
  if (-not $line.Trim().StartsWith('{')) { continue }
  try { $ev = $line | ConvertFrom-Json } catch { continue }
  switch ($ev.type) {
    'thread.started' { $threadId = $ev.thread_id }
    'turn.completed' { $usage = $ev.usage }
    'turn.failed'    { $errors += ($ev.error | ConvertTo-Json -Compress -Depth 5) }
    'error'          { $errors += [string]$ev.message }
    'item.completed' {
      if ($ev.item.type -eq 'agent_message') { $lastMessage = $ev.item.text }
      if ($ev.item.type -eq 'command_execution') { $commands++ }
    }
  }
}
if (-not $threadId -and $Resume) { $threadId = $Resume }

# ---------- validate result ----------
$result = $null; $resultOk = $false
if (Test-Path $ResultPath) {
  try {
    $result = [IO.File]::ReadAllText($ResultPath) | ConvertFrom-Json
    $req = @('status', 'summary', 'findings', 'files_changed', 'tests_run', 'open_questions', 'recommendations')
    $missing = $req | Where-Object { -not ($result.PSObject.Properties.Name -contains $_) }
    if ($missing) { $errors += "result.json missing: $($missing -join ',')" } else { $resultOk = $true }
  } catch { $errors += "result.json is not valid JSON: $($_.Exception.Message)" }
} else { $errors += 'no result.json written' }

# ---------- integrity check ----------
$after = Get-TreeState
$integrity = if (-not $isGit) { 'unchecked (not a git repo)' } elseif ($before -eq $after) { 'unchanged' } else { 'CHANGED' }

$meta = [ordered]@{
  run_dir          = $RunDir
  name             = $Name
  thread_id        = $threadId
  resumed_from     = $Resume
  codex_exe        = $CodexExe
  codex_version    = $CodexVersion
  auth             = ($authLine -split "`n" | Select-Object -First 1)
  sandbox          = $Sandbox
  worktree         = [bool]$Worktree
  cwd              = $ProjectRoot
  exit_code        = $exitCode
  timed_out        = $timedOut
  duration_s       = [math]::Round($sw.Elapsed.TotalSeconds, 1)
  usage            = $usage
  commands_run     = $commands
  result_valid     = $resultOk
  result_status    = if ($result) { $result.status } else { $null }
  tree_integrity   = $integrity
  errors           = $errors
}
[IO.File]::WriteAllText((Join-Path $RunDir 'meta.json'), ($meta | ConvertTo-Json -Depth 6), $utf8)

# ---------- log ----------
$runsMd = Join-Path $OrchDir 'RUNS.md'
$tok = if ($usage) { "$($usage.input_tokens) in / $($usage.output_tokens) out" } else { 'n/a' }
$rel = $RunDir.Substring($ProjectRoot.Length + 1)
$line = "| $stamp | $Name | $Sandbox$(if($Worktree){'+worktree'}) | ``$threadId`` | exit $exitCode | $(if($result){$result.status}else{'-'}) | $integrity | $tok | $rel |"
if (-not $NoLog) { Add-Content -Path $runsMd -Value $line -Encoding utf8 }

# ---------- report to caller ----------
$meta | ConvertTo-Json -Depth 6
if ($Sandbox -eq 'read-only' -and $integrity -eq 'CHANGED') {
  Fail 5 "working tree changed during a read-only run - inspect 'git status' (run dir: $rel)"
}
if ($timedOut)                        { Fail 4 "timed out after $TimeoutMinutes min (run dir: $rel)" }
if ($exitCode -ne 0 -or -not $resultOk) { Fail 4 "codex failed (exit $exitCode): $($errors -join ' | ') (see $rel\stderr.txt)" }
exit 0
