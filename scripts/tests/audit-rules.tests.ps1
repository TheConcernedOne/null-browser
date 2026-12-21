# Self-check for scripts/audit-rules.ps1. No framework: exits 1 on the first wrong result count.
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '..\audit-rules.ps1')
$head = 'a' * 40
$base = 'c' * 40
$plain = @('app/src/main/java/app/zen/browser/ui/main/TabTray.kt')
$risk = @('app/src/main/java/app/zen/browser/db/TabDao.kt')
$script:count = 0

function Check([string]$name, [bool]$ok, [string[]]$lines, [string[]]$files = $plain, [string]$branch = 'x', [string]$body) {
  if (-not $body) { $body = (@('## What', 'x', '', '## Audit', "Base: $base") + $lines + @('', '## Checklist')) -join "`r`n" }
  $p = @(Get-AuditProblems $body $head $base $files $branch)
  if (($p.Count -eq 0) -ne $ok) { Write-Output "FAIL: $name -> $($p -join '; ')"; exit 1 }
  $script:count++
}

$h = "Head: $head"
Check 'normal, one outside auditor' $true @('Author: claude', $h, 'Auditor: codex | pass')
Check 'no section' $false @() -body '## What'
Check 'only a commented-out section' $false @() -body "<!--`n## Audit`nAuthor: claude`n$h`nAuditor: codex | pass`n-->"
Check 'no author' $false @($h, 'Auditor: codex | pass')
Check 'stale head' $false @('Author: claude', "Head: $('b' * 40)", 'Auditor: codex | pass')
Check 'self audit' $false @('Author: codex', $h, 'Auditor: codex | pass')
Check 'TODO auditor line' $false @('Author: claude', $h, 'Auditor: claude-opus | TODO')
Check 'fallback with failures' $true @('Author: claude', $h, 'Auditor: codex | failed: quota', 'Auditor: gemini | failed: quota', 'Auditor: claude-opus | pass', 'Fallback: quota')
Check 'fallback without reason' $false @('Author: claude', $h, 'Auditor: codex | failed: quota', 'Auditor: claude-opus | pass')
Check 'fallback without trying outside' $false @('Author: claude', $h, 'Auditor: claude-opus | pass', 'Fallback: faster')
Check 'claude audits codex code without trying gemini' $false @('Author: codex', $h, 'Auditor: claude-opus | pass')
Check 'claude audits codex code after gemini failed' $true @('Author: codex', $h, 'Auditor: gemini | failed: quota', 'Auditor: claude-opus | pass')
Check 'risky, only the other vendor failed' $false @('Author: claude', $h, 'Auditor: codex | pass', 'Auditor: claude-opus | failed: x') $risk
Check 'unfinished fallback reason' $false @('Author: claude', $h, 'Auditor: codex | failed: q', 'Auditor: gemini | failed: q', 'Auditor: claude-opus | pass', 'Fallback: TODO why')
Check 'completed and failed' $false @('Author: claude', $h, 'Auditor: codex | pass', 'Auditor: codex | failed: x')
Check 'mixed authors, gemini plus opus' $true @('Author: claude, codex', $h, 'Auditor: gemini | pass', 'Auditor: claude-opus | pass', 'Fallback: no second outside vendor') $risk
Check 'stale base' $false @() -body "## Audit`nAuthor: claude`n$h`nBase: $('d' * 40)`nAuditor: codex | pass"
Check 'two headings' $false @() -body "## Audit`n## Audit`nAuthor: claude`n$h`nBase: $base`nAuditor: codex | pass"
Check 'risky with one auditor' $false @('Author: claude', $h, 'Auditor: codex | pass') $risk
Check 'risky with two' $true @('Author: claude', $h, 'Auditor: codex | pass', 'Auditor: gemini | pass') $risk
Check 'risky, one failed' $true @('Author: claude', $h, 'Auditor: codex | pass', 'Auditor: gemini | failed: quota') $risk
Check 'risky, no outside' $false @('Author: claude', $h, 'Auditor: codex | failed: x', 'Auditor: claude-opus | pass', 'Fallback: x') $risk
Check 'release branch is risky' $false @('Author: claude', $h, 'Auditor: codex | pass') $plain 'release/v1'
$a = @('Author: claude', $h, 'Auditor: codex | findings: 1', '- [low] (codex) y')
Check 'reported findings not listed' $false @('Author: claude', $h, 'Auditor: codex | findings: 2', '- [low] (codex) y')
Check 'disposition only inside the claim' $false ($a + '- [high] add a test: here')
Check 'finding with TODO' $false ($a + '- [high] x -> test: TODO')
Check 'finding with nothing' $false ($a + '- [medium] x')
Check 'finding with test' $true ($a + '- [high] x -> test: app/src/test/FooTest.kt')
Check 'finding with no-test reason' $true ($a + '- [high] x -> no-test: phone only')
Check 'finding with empty no-test' $false ($a + '- [high] x -> no-test:')
Check 'low finding needs nothing' $true ($a + '- [low] x')

foreach ($f in 'app/schemas/a.json', 'app/src/main/AndroidManifest.xml', 'app/build.gradle.kts', '.github/workflows/ci.yml', 'scripts/audit.ps1',
    'app/src/main/assets/extensions/reader/manifest.json', 'app/src/main/java/app/zen/browser/prefs/PasscodeChecker.kt',
    'app/src/main/java/app/zen/browser/ui/main/AndroidPermissionRequest.kt') {
  if (-not (Test-Risky @($f) 'x')) { Write-Output "FAIL: should be risky: $f"; exit 1 }; $script:count++
}
if (Test-Risky @('README.md', 'docs/WORKFLOW.md') 'x') { Write-Output 'FAIL: docs are not risky'; exit 1 }
foreach ($f in 'app/src/main/java/app/zen/browser/prefs/PrivatePasscode.kt', 'app/src/main/java/app/zen/browser/gecko/ExtensionState.kt', 'app/src/main/res/xml/backup_rules.xml') {
  if (-not (Test-Risky @($f) 'x')) { Write-Output "FAIL: should be risky: $f"; exit 1 }; $script:count++
}
# The runner: who still owes an Opus audit (authors, risky, passed, failed).
foreach ($c in @(@('codex', $true, 1, 0, $true), @('claude', $true, 1, 1, $false), @('claude,codex', $true, 1, 0, $true), @('claude', $false, 1, 0, $false), @('claude', $false, 0, 1, $true))) {
  if ((Test-NeedClaude ($c[0] -split ',') $c[1] $c[2] $c[3]) -ne $c[4]) { Write-Output "FAIL: need-claude $($c -join ' ')"; exit 1 }; $script:count++
}
# The gate must run from the base branch and never check out the PR's code.
$yml = Get-Content (Join-Path $PSScriptRoot '..\..\.github\workflows\audit.yml') -Raw
if ($yml -notmatch 'pull_request_target:' -or $yml -match '(?m)^\s*ref:') { Write-Output 'FAIL: audit.yml must use pull_request_target and check out the base'; exit 1 }; $script:count++

Write-Output "audit-rules: $($script:count + 1) checks passed"
