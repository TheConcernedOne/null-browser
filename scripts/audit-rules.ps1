# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at https://mozilla.org/MPL/2.0/.

# The one source of the audit rules (AGENTS.md "Audit"), used by audit.ps1, audit-check.ps1 and CI.
# Runs on Windows PowerShell 5.1 and pwsh.

$RiskyPatterns = @(
  '^app/schemas/'
  '/zen/browser/(db|passwords|backup|importer|provider|updates)/'
  'PasscodeChecker\.kt$'
  '/gecko/(Extensions|LoginStorage)\.kt$'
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

function Test-Risky([string[]]$Files, [string]$Branch) {
  ($Branch -like 'release/*') -or (@(Get-RiskyFiles $Files).Count -gt 0)
}

# Returns the list of problems with a PR body; empty means it passes.
function Get-AuditProblems([string]$Body, [string]$Head, [string[]]$Files, [string]$Branch) {
  $m = [regex]::Match(("$Body" -replace '<!--[\s\S]*?-->', ''), '(?ms)^## Audit[ \t]*\r?$(.*?)(?=^## |\z)')
  if (-not $m.Success) { return @('no "## Audit" section in the PR body') }
  $block = $m.Groups[1].Value
  $problems = @()

  $authors = @([regex]::Match($block, '(?m)^Author:[ \t]*([a-z, ]+?)[ \t]*\r?$').Groups[1].Value -split '[, ]+' | Where-Object { $_ })
  if (-not $authors) { return @('no "Author:" line (claude, codex, gemini or human)') }
  $bad = @($authors | Where-Object { $_ -notin 'claude', 'codex', 'gemini', 'human' })
  if ($bad) { $problems += "unknown author: $($bad -join ', ')" }

  $audited = [regex]::Match($block, '(?m)^Head:[ \t]*([0-9a-f]{40})[ \t]*\r?$').Groups[1].Value
  if ($audited -ne $Head) { $problems += "audit is for head '$audited', the PR head is '$Head': run the audit again" }

  $passed = @(); $failed = @()
  foreach ($line in [regex]::Matches($block, '(?m)^Auditor:[ \t]*([a-z-]+)[ \t]*\|[ \t]*(pass|findings|failed)')) {
    $name = $line.Groups[1].Value
    if (-not $AuditorVendor.ContainsKey($name)) { $problems += "unknown auditor: $name"; continue }
    if ($line.Groups[2].Value -eq 'failed') { $failed += $name } else { $passed += $name }
  }
  $passed = @($passed | Select-Object -Unique)
  $outside = @($passed | Where-Object { $AuditorVendor[$_] -notin $authors })
  $same = @($passed | Where-Object { $AuditorVendor[$_] -in $authors })

  if (-not $passed) { $problems += 'no auditor completed' }
  if ($same) {
    if ($block -notmatch '(?m)^Fallback:[ \t]*\S') { $problems += "$($same -join ', ') is the author's own vendor and there is no 'Fallback:' line" }
    if (-not $failed) { $problems += "same-vendor audit without a 'failed' line for an outside auditor" }
  }
  if (Test-Risky $Files $Branch) {
    if (-not $outside) { $problems += 'risky change: at least one auditor from another vendor is required' }
    if ($passed.Count -lt 2 -and -not $failed) { $problems += 'risky change: two auditors are required (or a recorded failed attempt)' }
  }

  foreach ($f in [regex]::Matches($block, '(?mi)^[ \t]*-[ \t]*\[(high|medium)\].*$')) {
    if ($f.Value -notmatch '(?<![-\w])(test|no-test|declined):[ \t]*(?!TODO)\S') {
      $problems += "finding without 'test:', 'no-test: <reason>' or 'declined: <reason>': $($f.Value.Trim())"
    }
  }
  $problems
}
