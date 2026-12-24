# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at https://mozilla.org/MPL/2.0/.

# CI gate: fails a PR that touches sensitive files (audit-rules.ps1) and whose body has no valid audit. Reads PR_BODY, BASE_SHA, HEAD_SHA, BRANCH.
# CI runs the base commit's copy of this script and the rules, so a PR cannot edit them for itself.
# It checks the text of the block; it cannot prove that an audit ran.
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'audit-rules.ps1')

$base = "$(git merge-base $env:BASE_SHA $env:HEAD_SHA)".Trim()
if ($LASTEXITCODE -ne 0) { Write-Output 'git merge-base failed'; exit 1 }
$files = Get-ChangedFiles "$base..$($env:HEAD_SHA)"
if ($LASTEXITCODE -ne 0 -or -not $files) { Write-Output 'git diff failed or is empty'; exit 1 }
if (-not ((Test-Risky $files $env:BRANCH) -or (Test-ClaimsRisky $env:PR_BODY))) { Write-Output 'No sensitive files changed: no audit needed.'; exit 0 }
$problems = @(Get-AuditProblems $env:PR_BODY $env:HEAD_SHA $base $files $env:BRANCH)
if ($problems) {
  Write-Output 'Audit check failed (see AGENTS.md "Audit"):'
  $problems | ForEach-Object { Write-Output " - $_" }
  exit 1
}
Write-Output 'Audit check passed.'
