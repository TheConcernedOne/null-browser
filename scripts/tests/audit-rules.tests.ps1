# Self-check for scripts/audit-rules.ps1. No framework: exits 1 on the first wrong result count.
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '..\audit-rules.ps1')
$head = 'a' * 40
$plain = @('app/src/main/java/app/zen/browser/ui/main/TabTray.kt')
$risk = @('app/src/main/java/app/zen/browser/db/TabDao.kt')
$script:count = 0

function Check([string]$name, [bool]$ok, [string[]]$lines, [string[]]$files = $plain, [string]$branch = 'x', [string]$body) {
  if (-not $body) { $body = (@('## What', 'x', '', '## Audit') + $lines + @('', '## Checklist')) -join "`r`n" }
  $p = @(Get-AuditProblems $body $head $files $branch)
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
Check 'fallback with failures' $true @('Author: claude', $h, 'Auditor: codex | failed: quota', 'Auditor: claude-opus | pass', 'Fallback: quota')
Check 'fallback without reason' $false @('Author: claude', $h, 'Auditor: codex | failed: quota', 'Auditor: claude-opus | pass')
Check 'fallback without trying outside' $false @('Author: claude', $h, 'Auditor: claude-opus | pass', 'Fallback: faster')
Check 'claude audits codex code' $true @('Author: codex', $h, 'Auditor: claude-opus | pass')
Check 'risky with one auditor' $false @('Author: claude', $h, 'Auditor: codex | pass') $risk
Check 'risky with two' $true @('Author: claude', $h, 'Auditor: codex | pass', 'Auditor: gemini | pass') $risk
Check 'risky, one failed' $true @('Author: claude', $h, 'Auditor: codex | pass', 'Auditor: gemini | failed: quota') $risk
Check 'risky, no outside' $false @('Author: claude', $h, 'Auditor: codex | failed: x', 'Auditor: claude-opus | pass', 'Fallback: x') $risk
Check 'release branch is risky' $false @('Author: claude', $h, 'Auditor: codex | pass') $plain 'release/v1'
$a = @('Author: claude', $h, 'Auditor: codex | findings: 1')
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
Write-Output "audit-rules: $($script:count + 1) checks passed"
