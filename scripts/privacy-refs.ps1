# Lists every `file:line` reference in PRIVACY.md with the source line it points to, so a person can see at a glance
# whether it still fits. Exits 1 when a file is missing, is ambiguous, or a line is past its end.
# Usage: .\scripts\privacy-refs.ps1 [-Notice PRIVACY.md]
param([string]$Notice = (Join-Path $PSScriptRoot '..\PRIVACY.md'))
$root = Split-Path $PSScriptRoot -Parent
$src = Join-Path $root 'app\src\main'
$files = @(Get-ChildItem $src -Recurse -File | ForEach-Object { $_.FullName.Substring($root.Length + 1).Replace('\', '/') })
$text = [IO.File]::ReadAllText((Resolve-Path $Notice), [Text.Encoding]::UTF8)
$seen = @{}   # bare name -> the full path last written in the notice
$bad = 0; $count = 0
foreach ($m in [regex]::Matches($text, '([A-Za-z0-9_./-]+\.(?:kt|xml|java)):(\d+(?:-\d+)?(?:,\d+(?:-\d+)?)*)')) {
    $name = $m.Groups[1].Value
    $hits = @($files | Where-Object { $_ -eq "app/src/main/$name" -or $_ -eq $name -or $_.EndsWith("/$name") })
    $leaf = $name.Substring($name.LastIndexOf('/') + 1)
    if ($hits.Count -gt 1 -and $seen.ContainsKey($leaf)) { $hits = @($hits | Where-Object { $_ -eq $seen[$leaf] }) }
    if ($hits.Count -ne 1) {
        $why = if ($hits.Count -eq 0) { 'MISSING FILE' } else { 'AMBIGUOUS FILE' }
        Write-Output "$why  $($m.Value)"; $bad++; continue
    }
    if ($name.Contains('/')) { $seen[$leaf] = $hits[0] }
    $lines = [IO.File]::ReadAllLines((Join-Path $root $hits[0]))
    foreach ($part in $m.Groups[2].Value.Split(',')) {
        $count++
        $from = [int]$part.Split('-')[0]; $to = [int]$part.Split('-')[-1]
        if ($from -lt 1 -or $to -gt $lines.Count) {
            Write-Output "PAST END  $name`:$part (file has $($lines.Count) lines)"; $bad++; continue
        }
        $line = $lines[$from - 1].Trim(); if ($line.Length -gt 90) { $line = $line.Substring(0, 90) }
        Write-Output "$name`:$part  |  $line"
    }
}
Write-Output "$count references checked, $bad problems."
if ($bad -gt 0) { exit 1 }
