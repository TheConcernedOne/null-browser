# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at https://mozilla.org/MPL/2.0/.

# The one source of the audit rules (AGENTS.md "Audit"), used by audit.ps1, audit-check.ps1 and CI.
# Runs on Windows PowerShell 5.1 and pwsh.

$RiskyPatterns = @(
  '^app/schemas/'
  '/zen/browser/(db|passwords|backup|importer|privacy|provider|updates)/'
  'Passcode\w*\.(kt|java)$'
  '/gecko/(Extension\w*|LoginStorage|ZenGeckoSession)\.kt$'
  '/res/xml/'
  '(Password|ImportFirefox|Backup)\w*\.kt$'
  '/(MainActivity|SettingsActivity|ZenBrowserApp)\.kt$'   # permission, passcode and restore code
  '/(HistoryRules|HistoryViewModel|HistoryEntry|PrivateTabs|TabLocks|LockSheets|LockSettings|RecentlyClosedStore|EngineSettings|SavedLogin|PagePrompts|UploadCopies)\.kt$'   # history, private tabs, locks, tracking settings, logins
  '/(LinkInApps|ExternalLinks|IncomingIntent|DownloadNaming|DownloadList|DownloadsActivity)\.kt$'   # links and file names from outside
  '/(PagePromptUi|DownloadService|DownloadTransfer|DownloadFiles|ThumbnailStore|DownloadsViewModel|ExtensionPromptUi|GeckoPrefs|HistoryActivity)\.kt$'   # page prompts, downloads, stored page thumbnails, extension prompts, gecko prefs, history screen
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

# Whether the runner should ask for a Claude Opus audit after trying codex/gemini. $Passed and $Failed are counts.
# If Claude wrote none of the code, Opus fills any shortfall. If Claude wrote some, Opus is only a fallback:
# normal change with nothing passed, or a risky one with a single outside pass and no recorded failure.
# A risky change with no outside pass gets no Opus: it waits.
function Test-NeedClaude([string[]]$Authors, [bool]$Risky, [int]$Passed, [int]$Failed) {
  $want = if ($Risky) { 2 } else { 1 }
  if ($Passed -ge $want) { return $false }
  if ('claude' -notin $Authors) { return $true }
  if ($Risky) { return ($Passed -eq 1 -and $Failed -eq 0) }
  $Passed -eq 0
}

# HTML comments and fenced code are not part of the PR's text, whichever opens first. An unclosed fence hides the rest.
$NotText = '(?ms)<!--.*?(?:-->|\z)|^[ \t]{0,3}(`{3,}|~{3,}).*?(^[ \t]{0,3}\1[`~]*[ \t]*\r?$|\z)'

# One heading pattern for every reader, case-insensitive: '## audit' is the section too, so casing can never hide a Risk: line or a second block.
$AuditHeading = '^## Audit[ \t]*\r?$'

# A PR audited with -ForceRisky says so in its block; the check then holds it to the risky rules (stricter only).
function Test-ClaimsRisky([string]$Body) {
  ("$Body" -replace $NotText, '') -match "(?msi)$AuditHeading(?:(?!^## ).)*?^Risk:[ \t]*risky[ \t]*\r?`$"
}

# Returns the list of problems with a PR body; empty means it passes.
function Get-AuditProblems([string]$Body, [string]$Head, [string]$Base, [string[]]$Files, [string]$Branch) {
  $sections = [regex]::Matches(("$Body" -replace $NotText, ''), "(?msi)$AuditHeading(.*?)(?=^## |\z)")
  if ($sections.Count -eq 0) { return @('no "## Audit" section in the PR body') }
  if ($sections.Count -gt 1) { return @('more than one "## Audit" heading: replace the template section, heading included') }
  $block = $sections[0].Groups[1].Value
  $problems = @()
  foreach ($field in 'Author', 'Head', 'Base') {
    if ([regex]::Matches($block, "(?m)^$($field):").Count -gt 1) { $problems += "more than one '$($field):' line" }
  }

  $authors = @([regex]::Match($block, '(?m)^Author:[ \t]*([a-z, ]+?)[ \t]*\r?$').Groups[1].Value -split '[, ]+' | Where-Object { $_ })
  if (-not $authors) { return @('no "Author:" line (claude, codex, gemini or human)') }
  $bad = @($authors | Where-Object { $_ -notin 'claude', 'codex', 'gemini', 'human' })
  if ($bad) { $problems += "unknown author: $($bad -join ', ')" }

  $audited = [regex]::Match($block, '(?m)^Head:[ \t]*([0-9a-f]{40})[ \t]*\r?$').Groups[1].Value
  if ($audited -ne $Head) { $problems += "audit is for head '$audited', the PR head is '$Head': run the audit again" }
  $auditedBase = [regex]::Match($block, '(?m)^Base:[ \t]*([0-9a-f]{40})[ \t]*\r?$').Groups[1].Value
  if ($auditedBase -ne $Base) { $problems += "audit compared against base '$auditedBase', the PR's merge base is '$Base': run the audit again" }

  $passed = @(); $failed = @()
  foreach ($line in [regex]::Matches($block, '(?m)^Auditor:.*$')) {
    $text = $line.Value.TrimEnd()
    if ($text -cnotmatch '^Auditor:[ \t]*(codex|gemini|claude-opus)[ \t]*\|[ \t]*(pass|findings:[ \t]*([1-9]\d*)|failed:[ \t]*(?!TODO\b)\S.*)$') {
      $problems += "unfinished or malformed line: $text"; continue
    }
    $name = $Matches[1]; $status = $Matches[2]; $count = $Matches[3]
    if ($status -like 'failed*') { $failed += $name; continue }
    $passed += $name
    if ($count) {
      $listed = [regex]::Matches($block, "(?mi)^[ \t]*-[ \t]*\[(high|medium|low)\][ \t]*\($name\)").Count
      if ($listed -lt [int]$count) { $problems += "$name reports findings that are not listed as '- [severity] ($name) ...'" }
    }
  }
  $passed = @($passed | Select-Object -Unique)
  $both = @($passed | Where-Object { $_ -in $failed })
  if ($both) { $problems += "$($both -join ', ') is listed as both completed and failed" }

  # One rule: short of the required number of outside auditors, every other outside auditor must have been tried.
  $risky = (Test-Risky $Files $Branch) -or (Test-ClaimsRisky $Body)
  $want = if ($risky) { 2 } else { 1 }
  $eligible = @($AuditorVendor.Keys | Where-Object { $AuditorVendor[$_] -notin $authors })
  $outside = @($passed | Where-Object { $_ -in $eligible })
  $untried = @($eligible | Where-Object { $_ -notin $passed -and $_ -notin $failed })
  # Claude usage is the scarce one: Opus stands in only after codex and gemini were tried.
  $cli = @($eligible | Where-Object { $_ -ne 'claude-opus' })
  if ('claude-opus' -in $passed -and @($cli | Where-Object { $_ -in $passed }).Count -lt [Math]::Min($want, $cli.Count) -and ($untried | Where-Object { $_ -in $cli })) {
    $problems += 'Claude Opus stood in before codex and gemini were tried'
  }
  if (-not $passed) { $problems += 'no auditor completed' }
  if ($outside.Count -lt $want -and $untried) { $problems += "not tried: $($untried -join ', ') (run it, or record 'failed: <why>')" }
  # Opus owed by the runner's own rule, e.g. the second auditor of a risky mixed-author change.
  $lost = @($failed | Where-Object { $_ -in $eligible }).Count
  if (-not $untried -and 'claude-opus' -notin ($passed + $failed) -and (Test-NeedClaude $authors $risky $outside.Count $lost)) {
    $problems += "not tried: claude-opus (run it, or record 'failed: <why>')"
  }
  if ($risky -and -not $outside) { $problems += 'risky change: at least one auditor from another vendor is required' }

  # The only own-vendor auditor ever allowed is Claude Opus, as a fallback.
  $same = @($passed | Where-Object { $_ -notin $eligible })
  if ($same | Where-Object { $_ -ne 'claude-opus' }) { $problems += "$($same -join ', ') audited its own vendor's work" }
  $substitute = 'claude-opus' -in $passed -and ($same -or ($failed | Where-Object { $_ -in $eligible }))
  if ($substitute -and $block -notmatch '(?m)^Fallback:[ \t]*(?!TODO\b)\S') { $problems += "Claude Opus was a fallback and there is no 'Fallback:' reason" }

  foreach ($f in [regex]::Matches($block, '(?mi)^[ \t]*-[ \t]*\[(high|medium)\].*$')) {
    if ($f.Value.TrimEnd() -notmatch '->[ \t]*(test|no-test|declined):(?!.*->[ \t]*(test|no-test|declined):)[ \t]*(?!TODO\b)\S') {
      $problems += "finding without '-> test:', '-> no-test: <reason>' or '-> declined: <reason>': $($f.Value.Trim())"
    }
  }
  $problems
}
