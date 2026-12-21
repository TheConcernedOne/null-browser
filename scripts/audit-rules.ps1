# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at https://mozilla.org/MPL/2.0/.

# The one source of the audit rules (AGENTS.md "Audit"), used by audit.ps1, audit-check.ps1 and CI.
# Runs on Windows PowerShell 5.1 and pwsh.

$RiskyPatterns = @(
  '^app/schemas/'
  '/zen/browser/(db|passwords|backup|importer|provider|updates)/'
  'Passcode\w*\.(kt|java)$'
  '/gecko/(Extension\w*|LoginStorage)\.kt$'
  '/res/xml/'
  '/assets/extensions/'
  'AndroidManifest\.xml$'
  'Permission\w*\.kt$'
  '\.gradle(\.kts)?$'
  '(^|/)gradle\.properties$'
  '^gradle/'
  '^gradlew(\.bat)?$'
  '^\.github/'
  '^scripts/'
  '^orchestration/bin/'
)
$AuditorVendor = @{ 'codex' = 'codex'; 'gemini' = 'gemini'; 'claude-opus' = 'claude' }

function Get-RiskyFiles([string[]]$Files) {
  $re = $RiskyPatterns -join '|'
  @($Files | Where-Object { $_ -cmatch $re })
}

# -z: git quotes unusual paths in its line output, which would dodge the patterns.
function Get-ChangedFiles([string]$Range) {
  @(((git -c core.quotepath=false diff -z --name-only --no-renames $Range) -join "`n") -split "`0" | Where-Object { $_ })
}

function Test-Risky([string[]]$Files, [string]$Branch) {
  ($Branch -like 'release/*') -or (@(Get-RiskyFiles $Files).Count -gt 0)
}

# Whether the runner still owes a Claude Opus audit: too few auditors, unless Claude wrote the code
# and one outside auditor passed while the other has a recorded failure.
function Test-NeedClaude([string[]]$Authors, [bool]$Risky, [int]$Passed, [int]$Failed) {
  $want = if ($Risky) { 2 } else { 1 }
  ($Passed -lt $want) -and -not ('claude' -in $Authors -and $Passed -gt 0 -and $Failed -gt 0)
}

# Returns the list of problems with a PR body; empty means it passes.
function Get-AuditProblems([string]$Body, [string]$Head, [string]$Base, [string[]]$Files, [string]$Branch) {
  $sections = [regex]::Matches(("$Body" -replace '<!--[\s\S]*?-->', ''), '(?ms)^## Audit[ \t]*\r?$(.*?)(?=^## |\z)')
  if ($sections.Count -eq 0) { return @('no "## Audit" section in the PR body') }
  if ($sections.Count -gt 1) { return @('more than one "## Audit" heading: replace the template section, heading included') }
  $block = $sections[0].Groups[1].Value
  $problems = @()

  $authors = @([regex]::Match($block, '(?m)^Author:[ \t]*([a-z, ]+?)[ \t]*\r?$').Groups[1].Value -split '[, ]+' | Where-Object { $_ })
  if (-not $authors) { return @('no "Author:" line (claude, codex, gemini or human)') }
  $bad = @($authors | Where-Object { $_ -notin 'claude', 'codex', 'gemini', 'human' })
  if ($bad) { $problems += "unknown author: $($bad -join ', ')" }

  $audited = [regex]::Match($block, '(?m)^Head:[ \t]*([0-9a-f]{40})[ \t]*\r?$').Groups[1].Value
  if ($audited -ne $Head) { $problems += "audit is for head '$audited', the PR head is '$Head': run the audit again" }
  $auditedBase = [regex]::Match($block, '(?m)^Base:[ \t]*([0-9a-f]{40})[ \t]*\r?$').Groups[1].Value
  if ($auditedBase -ne $Base) { $problems += "audit compared against base '$auditedBase', the PR's merge base is '$Base': run the audit again" }

  $passed = @(); $failed = @()
  foreach ($line in [regex]::Matches($block, '(?m)^Auditor:[ \t]*([a-z-]+)[ \t]*\|[ \t]*(pass|findings|failed)(?::[ \t]*(\d+))?')) {
    $name = $line.Groups[1].Value
    if (-not $AuditorVendor.ContainsKey($name)) { $problems += "unknown auditor: $name"; continue }
    if ($line.Groups[2].Value -eq 'failed') { $failed += $name; continue }
    $passed += $name
    if ($line.Groups[2].Value -eq 'findings') {
      $listed = [regex]::Matches($block, "(?mi)^[ \t]*-[ \t]*\[(high|medium|low)\][ \t]*\($name\)").Count
      if (-not $line.Groups[3].Success -or $listed -lt [int]$line.Groups[3].Value) { $problems += "$name reports findings that are not listed as '- [severity] ($name) ...'" }
    }
  }
  $passed = @($passed | Select-Object -Unique)
  $both = @($passed | Where-Object { $_ -in $failed })
  if ($both) { $problems += "$($both -join ', ') is listed as both completed and failed" }
  $outside = @($passed | Where-Object { $AuditorVendor[$_] -notin $authors })
  $same = @($passed | Where-Object { $AuditorVendor[$_] -in $authors })
  $risky = Test-Risky $Files $Branch
  $cli = @('codex', 'gemini' | Where-Object { $_ -notin $authors })
  $untried = @($cli | Where-Object { $_ -notin $passed -and $_ -notin $failed })
  $cliPassed = @($cli | Where-Object { $_ -in $passed })

  if (-not $passed) { $problems += 'no auditor completed' }
  if ($untried -and ($risky -or -not $cliPassed)) { $problems += "not tried: $($untried -join ', ') (run it, or record 'failed: <why>')" }
  if ($same) {
    if ($block -notmatch '(?m)^Fallback:[ \t]*(?!TODO)\S') { $problems += "$($same -join ', ') is the author's own vendor and there is no 'Fallback:' reason" }
    if (-not $risky -and $cliPassed) { $problems += 'same-vendor audit is only a fallback' }
  }
  if ($risky) {
    if (-not $outside) { $problems += 'risky change: at least one auditor from another vendor is required' }
    if ($passed.Count -lt 2 -and -not $failed) { $problems += 'risky change: two auditors are required (or a recorded failed attempt)' }
  }

  foreach ($f in [regex]::Matches($block, '(?mi)^[ \t]*-[ \t]*\[(high|medium)\].*$')) {
    if ($f.Value -notmatch '->[ \t]*(test|no-test|declined):[ \t]*(?!TODO)[^\s>][^>]*$') {
      $problems += "finding without '-> test:', '-> no-test: <reason>' or '-> declined: <reason>': $($f.Value.Trim())"
    }
  }
  $problems
}
