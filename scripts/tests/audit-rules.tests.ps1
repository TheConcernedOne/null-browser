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
Check 'claude audits codex code after gemini failed' $true @('Author: codex', $h, 'Auditor: gemini | failed: quota', 'Auditor: claude-opus | pass', 'Fallback: quota')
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
$cg = @('Author: codex', $h, 'Auditor: gemini | pass')
Check 'codex never audits codex' $false ($cg + @('Auditor: codex | pass', 'Fallback: faster')) $risk
Check 'codex self-audit after gemini failed' $false @('Author: codex', $h, 'Auditor: gemini | failed: q', 'Auditor: codex | pass', 'Fallback: q')
Check 'risky codex, opus plus gemini is the plan' $true ($cg + 'Auditor: claude-opus | pass') $risk
Check 'risky codex, opus not tried' $false ($cg + 'Auditor: codex | failed: self') $risk
Check 'risky codex, opus failed' $true ($cg + 'Auditor: claude-opus | failed: quota') $risk
Check 'risky human, opus not tried' $false @('Author: human', $h, 'Auditor: codex | pass', 'Auditor: gemini | failed: q') $risk
$cl = @('Author: claude', $h, 'Auditor: codex | pass')
foreach ($bad in 'Auditor: gemini | failed', 'Auditor: gemini | failed:', 'Auditor: gemini | failed: TODO', 'Auditor: claude-opus | TODO', 'Auditor: gemini | findings: 0', 'Auditor: gemini | passed') {
  Check "malformed: $bad" $false ($cl + $bad)
}
$a = @('Author: claude', $h, 'Auditor: codex | findings: 1', '- [low] (codex) y')
Check 'reported findings not listed' $false @('Author: claude', $h, 'Auditor: codex | findings: 2', '- [low] (codex) y')
Check 'disposition only inside the claim' $false ($a + '- [high] add a test: here')
Check 'finding with TODO' $false ($a + '- [high] x -> test: TODO')
Check 'finding with nothing' $false ($a + '- [medium] x')
Check 'finding with test' $true ($a + '- [high] x -> test: app/src/test/FooTest.kt')
Check 'finding with no-test reason' $true ($a + '- [high] x -> no-test: phone only')
Check 'finding with empty no-test' $false ($a + '- [high] x -> no-test:')
foreach ($ok in '-> no-test: UI label in Settings > About', '-> declined: count > 0 is enforced', '-> test: TodoListTest.kt') {
  Check "disposition: $ok" $true ($a + "- [high] x $ok")
}
Check 'disposition: arrow in the reason' $true ($a + '- [high] x -> no-test: needs Settings -> Permissions on a phone')
Check 'disposition: last marker is TODO' $false ($a + '- [high] writes -> test: nothing -> test: TODO')
$valid = "## Audit`nAuthor: claude`n$h`nBase: $base`nAuditor: codex | pass"
$fence = '```'
Check 'audit only inside a code fence' $false @() -body "$fence`n$valid`n$fence"
Check 'audit inside an unclosed fence' $false @() -body "~~~`n$valid"
Check 'fenced example beside a real block' $true @() -body "$fence`r`n## Audit`r`n$fence`r`n$valid"
Check 'mixed risky, opus line deleted' $false @('Author: claude, codex', $h, 'Auditor: gemini | pass') $risk
Check 'mixed risky, opus failed' $true @('Author: claude, codex', $h, 'Auditor: gemini | pass', 'Auditor: claude-opus | failed: quota') $risk
Check 'audit inside an unclosed comment' $false @() -body "<!-- hidden`n$valid"
Check 'second author line' $false @('Author: claude', $h, 'Auditor: codex | pass', 'Author: codex')
Check 'second head line' $false @('Author: claude', $h, 'Auditor: codex | pass', $h)
Check 'low finding needs nothing' $true ($a + '- [low] x')
Check 'lowercase heading is a section' $true @() -body "## audit`nAuthor: claude`n$h`nBase: $base`nAuditor: codex | pass"
Check 'lowercase heading cannot hide a risky claim' $false @() -body "## audit`nAuthor: claude`n$h`nBase: $base`nRisk: risky`nAuditor: codex | pass"
Check 'upper and lowercase headings are two' $false @() -body "## Audit`n## audit`nAuthor: claude`n$h`nBase: $base`nAuditor: codex | pass"

foreach ($f in 'app/schemas/a.json', 'app/src/main/AndroidManifest.xml', 'app/build.gradle.kts', '.github/workflows/ci.yml', 'scripts/audit.ps1',
    'app/src/main/assets/extensions/reader/manifest.json', 'app/src/main/java/app/zen/browser/prefs/PasscodeChecker.kt',
    'app/src/main/java/app/zen/browser/ui/main/AndroidPermissionRequest.kt') {
  if (-not (Test-Risky @($f) 'x')) { Write-Output "FAIL: should be risky: $f"; exit 1 }; $script:count++
}
if (Test-Risky @('README.md', 'docs/WORKFLOW.md') 'x') { Write-Output 'FAIL: docs are not risky'; exit 1 }
foreach ($f in 'app/src/main/java/app/zen/browser/gecko/LoginStorage.kt', 'app/src/main/java/app/zen/browser/gecko/ZenGeckoSession.kt', 'app/src/main/java/app/zen/browser/ui/main/MainActivity.kt', 'app/src/main/java/app/zen/browser/ui/settings/SettingsActivity.kt', 'app/src/main/java/app/zen/browser/ZenBrowserApp.kt', 'app/src/main/java/app/zen/browser/gecko/HistoryRules.kt', 'app/src/main/java/app/zen/browser/ui/history/HistoryViewModel.kt', 'app/src/main/java/app/zen/browser/model/HistoryEntry.kt', 'app/src/main/java/app/zen/browser/ui/main/PrivateTabs.kt', 'app/src/main/java/app/zen/browser/gecko/EngineSettings.kt', 'app/src/main/java/app/zen/browser/model/SavedLogin.kt', 'app/src/main/java/app/zen/browser/gecko/PagePrompts.kt', 'app/src/main/java/app/zen/browser/ui/main/LinkInApps.kt', 'app/src/main/java/app/zen/browser/gecko/ExternalLinks.kt', 'app/src/main/java/app/zen/browser/ui/main/IncomingIntent.kt', 'app/src/main/java/app/zen/browser/service/DownloadNaming.kt', 'app/src/main/java/app/zen/browser/ui/main/PagePromptUi.kt', 'app/src/main/java/app/zen/browser/service/DownloadService.kt', 'app/src/main/java/app/zen/browser/ui/main/ThumbnailStore.kt', 'app/src/main/java/app/zen/browser/service/DownloadList.kt', 'app/src/main/java/app/zen/browser/ui/downloads/DownloadsActivity.kt',
    'app/src/main/java/app/zen/browser/prefs/PrivatePasscode.kt', 'app/src/main/java/app/zen/browser/gecko/ExtensionState.kt', 'app/src/main/res/xml/backup_rules.xml', 'app/src/main/java/app/zen/browser/ui/settings/PasswordAuthentication.kt', 'app/src/main/java/app/zen/browser/ui/settings/ImportFirefoxViewModel.kt',
    'app/src/main/java/app/zen/browser/ui/downloads/DownloadsViewModel.kt', 'app/src/main/java/app/zen/browser/ui/main/ExtensionPromptUi.kt', 'app/src/main/java/app/zen/browser/gecko/GeckoPrefs.kt', 'app/src/main/java/app/zen/browser/ui/history/HistoryActivity.kt',
    'app/src/main/java/app/zen/browser/ui/main/TabLocks.kt', 'app/src/main/java/app/zen/browser/ui/main/LockSheets.kt', 'app/src/main/java/app/zen/browser/ui/settings/LockSettings.kt', 'app/src/main/java/app/zen/browser/ui/main/RecentlyClosedStore.kt', 'app/src/main/java/app/zen/browser/passwords/PasswordGenerator.kt', 'app/src/main/java/app/zen/browser/backup/BackupFile.kt', 'app/src/main/java/app/zen/browser/service/DownloadTransfer.kt', 'app/src/main/java/app/zen/browser/service/DownloadFiles.kt', 'app/src/main/java/app/zen/browser/ui/settings/BackupViewModel.kt', 'app/src/main/java/app/zen/browser/privacy/ClearOnExit.kt', 'app/src/main/java/app/zen/browser/gecko/UploadCopies.kt') {
  if (-not (Test-Risky @($f) 'x')) { Write-Output "FAIL: should be risky: $f"; exit 1 }; $script:count++
  if (-not (Test-Path (Join-Path $PSScriptRoot "../../$f"))) { Write-Output "FAIL: $f was moved or renamed: update audit-rules.ps1"; exit 1 }; $script:count++
}
# The runner: who still owes an Opus audit (authors, risky, passed, failed).
foreach ($c in @(@('codex', $true, 1, 0, $true), @('claude', $true, 1, 1, $false), @('claude,codex', $true, 1, 0, $true), @('claude', $false, 1, 0, $false), @('claude', $false, 0, 1, $true), @('claude', $true, 0, 2, $false), @('codex', $false, 0, 1, $true), @('claude', $true, 2, 0, $false))) {
  if ((Test-NeedClaude ($c[0] -split ',') $c[1] $c[2] $c[3]) -ne $c[4]) { Write-Output "FAIL: need-claude $($c -join ' ')"; exit 1 }; $script:count++
}
# -ForceRisky: an off-list change whose block says "Risk: risky" needs two auditors.
Check 'forced risky, one auditor' $false @('Author: claude', $h, 'Risk: risky', 'Auditor: codex | pass')
Check 'forced risky, two auditors' $true @('Author: claude', $h, 'Risk: risky', 'Auditor: codex | pass', 'Auditor: gemini | pass')
Check 'normal block stays normal' $true @('Author: claude', $h, 'Risk: normal', 'Auditor: codex | pass')
if (-not (Test-ClaimsRisky "## Audit`nRisk: risky`n## Checklist")) { Write-Output 'FAIL: claim not seen'; exit 1 }; $script:count++
if (-not (Test-ClaimsRisky "## audit`nRisk: risky`n## Checklist")) { Write-Output 'FAIL: lowercase claim not seen'; exit 1 }; $script:count++
if (Test-ClaimsRisky "<!--`n## Audit`nRisk: risky`n-->") { Write-Output 'FAIL: commented claim counted'; exit 1 }; $script:count++
if (Test-ClaimsRisky "## Audit`nRisk: normal`n## Notes`nRisk: risky") { Write-Output 'FAIL: claim outside the audit section counted'; exit 1 }; $script:count++
# The rename check must also run when app source changes, and audit.ps1 must offer the override for files outside the list.
if ((Get-Content (Join-Path $PSScriptRoot '..\..\.github\workflows\audit-tests.yml') -Raw) -notmatch "app/src/main/java/\*\*") { Write-Output 'FAIL: audit-tests.yml must run on app source changes'; exit 1 }; $script:count++
$auditText = Get-Content (Join-Path $PSScriptRoot '..\audit.ps1') -Raw
if ($auditText -notmatch '\[switch\]\$ForceRisky' -or $auditText -notmatch '\$ForceRisky -or \(Test-Risky') { Write-Output 'FAIL: audit.ps1 lost -ForceRisky'; exit 1 }; $script:count++
# The two "test" jobs must not share a name.
if ((Get-Content (Join-Path $PSScriptRoot '..\..\.github\workflows\audit-tests.yml') -Raw) -match '(?m)^  test:') { Write-Output 'FAIL: audit-tests.yml job name collides with ci.yml'; exit 1 }; $script:count++
# The gate must run from the base branch and never check out the PR's code.
$yml = Get-Content (Join-Path $PSScriptRoot '..\..\.github\workflows\audit.yml') -Raw
# BUG-029: GitHub blocks pull_request_target on public repositories, so the check never started.
if ($yml -notmatch '(?m)^  pull_request:' -or $yml -match '(?m)^\s*pull_request_target:') { Write-Output 'FAIL: audit.yml must use the pull_request trigger'; exit 1 }; $script:count++
$refs = @([regex]::Matches($yml, '(?m)^\s*ref:[ \t]*(.*?)[ \t]*\r?$') | ForEach-Object { $_.Groups[1].Value })
if ($refs.Count -ne 1 -or $refs[0] -ne '${{ github.event.pull_request.base.sha }}') { Write-Output 'FAIL: audit.yml must check out only the base commit'; exit 1 }; $script:count++

# The gate end to end in a throwaway repository: no audit for ordinary files, one for sensitive files and release branches.
$gate = Join-Path $PSScriptRoot '../audit-check.ps1'
$repo = Join-Path ([IO.Path]::GetTempPath()) "audit-check-$PID"
$git = @('-c', 'user.name=t', '-c', 'user.email=t@example.invalid', '-c', 'commit.gpgsign=false', '-c', 'core.autocrlf=false')
New-Item -ItemType Directory $repo | Out-Null
Push-Location $repo
try {
  git init -q
  git @git commit -q --allow-empty -m base
  $env:BASE_SHA = "$(git rev-parse HEAD)"
  $forced = "## Audit`nAuthor: claude`nHead: $('a' * 40)`nBase: $('c' * 40)`nRisk: risky`nAuditor: codex | pass"
  foreach ($c in @(@('README.md', 'x', 0, 'no audit needed'), @('README.md', 'x', 1, 'audit is for head', $forced), @('README.md', 'release/v2', 1, 'no "## Audit" section'), @('app/src/main/java/app/zen/browser/db/TabDao.kt', 'x', 1, 'no "## Audit" section'))) {
    git checkout -q --detach $env:BASE_SHA
    New-Item -ItemType File -Force $c[0] | Out-Null
    git add .
    git @git commit -q -m change
    $env:HEAD_SHA = "$(git rev-parse HEAD)"
    $env:BRANCH = $c[1]
    $env:PR_BODY = if ($c.Count -gt 4) { $c[4] } else { '## What' }
    $said = (& $gate) -join "`n"
    if ($LASTEXITCODE -ne $c[2] -or -not $said.Contains($c[3])) { throw "FAIL: gate on $($c[0]) in $($c[1]) -> exit ${LASTEXITCODE}: $said" }
    $script:count++
  }
} finally {
  Pop-Location
  Remove-Item -Recurse -Force $repo
  Remove-Item Env:BASE_SHA, Env:HEAD_SHA, Env:PR_BODY, Env:BRANCH -ErrorAction SilentlyContinue
}

Write-Output "audit-rules: $($script:count + 1) checks passed"
exit 0
