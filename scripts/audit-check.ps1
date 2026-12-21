# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at https://mozilla.org/MPL/2.0/.

# CI gate: fails a PR whose body has no valid audit. Reads PR_BODY, BASE_SHA, HEAD_SHA, BRANCH.
# It checks the text of the block; it cannot prove that an audit ran.
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'audit-rules.ps1')

$files = @(git diff --name-only --no-renames "$($env:BASE_SHA)...$($env:HEAD_SHA)")
if ($LASTEXITCODE -ne 0) { Write-Output 'git diff failed'; exit 1 }
$problems = @(Get-AuditProblems $env:PR_BODY $env:HEAD_SHA $files $env:BRANCH)
if ($problems) {
  Write-Output 'Audit check failed (see AGENTS.md "Audit"):'
  $problems | ForEach-Object { Write-Output " - $_" }
  exit 1
}
Write-Output 'Audit check passed.'
