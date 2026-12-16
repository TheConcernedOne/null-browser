#!/usr/bin/env pwsh
<#
.SYNOPSIS
    Downloads GeckoView AARs for zen-android (unofficial) and installs them to mavenLocal()
.DESCRIPTION
    Fetches GeckoView 161.0.20261130185826 (matching Zen Desktop Firefox 161.0)
    from maven.mozilla.org and installs to local Maven repository (~/.m2/repository).
#>

param(
    [string]$GeckoViewVersion = "161.0.20261130185826",
    [string]$MavenRepo = "https://maven.mozilla.org/maven2",
    [string]$MavenLocal = "$env:USERPROFILE\.m2\repository"
)

$Artifacts = @(
    @{ Id = "geckoview";           Classifier = ""; Required = $true },
    @{ Id = "geckoview-webgl";     Classifier = ""; Required = $false },
    @{ Id = "geckoview-multiprocess"; Classifier = ""; Required = $false }
)

Write-Host "=== GeckoView $GeckoViewVersion Downloader ===" -ForegroundColor Cyan
Write-Host "Target: $MavenLocal" -ForegroundColor Gray
Write-Host ""

# Ensure mavenLocal directory exists
if (-not (Test-Path $MavenLocal)) {
    New-Item -ItemType Directory -Path $MavenLocal -Force | Out-Null
}

foreach ($artifact in $Artifacts) {
    $artifactId = $artifact.Id
    $classifier = $artifact.Classifier
    $required = $artifact.Required
    
    $fileName = if ($classifier) { "${artifactId}-${GeckoViewVersion}-${classifier}.aar" } else { "${artifactId}-${GeckoViewVersion}.aar" }
    $url = "${MavenRepo}/org/mozilla/geckoview/${artifactId}/${GeckoViewVersion}/${fileName}"
    $destPath = "${MavenLocal}/org/mozilla/geckoview/${artifactId}/${GeckoViewVersion}/${fileName}"
    $pomPath = "${MavenLocal}/org/mozilla/geckoview/${artifactId}/${GeckoViewVersion}/${artifactId}-${GeckoViewVersion}.pom"
    
    Write-Host "Downloading: $artifactId..." -ForegroundColor Yellow
    
    try {
        # Create directory
        $dir = Split-Path $destPath -Parent
        if (-not (Test-Path $dir)) {
            New-Item -ItemType Directory -Path $dir -Force | Out-Null
        }
        
        # Download AAR
        Invoke-WebRequest -Uri $url -OutFile $destPath -ErrorAction Stop
        Write-Host "  [OK] AAR: $fileName" -ForegroundColor Green
        
        # Generate minimal POM
        $pomContent = @"
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <groupId>org.mozilla.geckoview</groupId>
    <artifactId>${artifactId}</artifactId>
    <version>${GeckoViewVersion}</version>
    <packaging>aar</packaging>
    <name>GeckoView ${artifactId}</name>
    <url>https://geckoview.dev</url>
    <licenses>
        <license>
            <name>Mozilla Public License 2.0</name>
            <url>http://mozilla.org/MPL/2.0/</url>
        </license>
    </licenses>
</project>
"@
        Set-Content -Path $pomPath -Value $pomContent -Encoding UTF8
        Write-Host "  [OK] POM generated" -ForegroundColor Green
        
    } catch {
        if ($required) {
            Write-Host "  [FAIL] Required artifact missing: $($_.Exception.Message)" -ForegroundColor Red
            exit 1
        } else {
            Write-Host "  [SKIP] Optional artifact not found (may be included in main)" -ForegroundColor Yellow
        }
    }
}

Write-Host ""
Write-Host "=== Installing to mavenLocal ===" -ForegroundColor Cyan

# Use mvn to install (handles dependencies properly)
foreach ($artifact in $Artifacts) {
    $artifactId = $artifact.Id
    $fileName = "${artifactId}-${GeckoViewVersion}.aar"
    $filePath = "${MavenLocal}/org/mozilla/geckoview/${artifactId}/${GeckoViewVersion}/${fileName}"
    
    if (-not (Test-Path $filePath)) {
        Write-Host "  [SKIP] $artifactId not downloaded" -ForegroundColor Yellow
        continue
    }
    
    Write-Host "Installing $artifactId..." -ForegroundColor Yellow
    $result = mvn install:install-file `
        -Dfile="$filePath" `
        -DgroupId=org.mozilla.geckoview `
        -DartifactId=$artifactId `
        -Dversion=$GeckoViewVersion `
        -Dpackaging=aar `
        -DgeneratePom=true `
        -DlocalRepositoryPath="$MavenLocal" `
        -q
    
    if ($LASTEXITCODE -eq 0) {
        Write-Host "  [OK] Installed" -ForegroundColor Green
    } else {
        Write-Host "  [WARN] Install failed (may already exist)" -ForegroundColor Yellow
    }
}

Write-Host ""
Write-Host "=== Verification ===" -ForegroundColor Cyan
foreach ($artifact in $Artifacts) {
    $artifactId = $artifact.Id
    $required = $artifact.Required
    $checkPath = "${MavenLocal}/org/mozilla/geckoview/${artifactId}/${GeckoViewVersion}/${artifactId}-${GeckoViewVersion}.aar"
    if (Test-Path $checkPath) {
        $size = [math]::Round((Get-Item $checkPath).Length / 1MB, 1)
        Write-Host "  [OK] ${artifactId}: ${size} MB" -ForegroundColor Green
    } elseif ($required) {
        Write-Host "  [MISSING] ${artifactId}: NOT FOUND (REQUIRED)" -ForegroundColor Red
    } else {
        Write-Host "  [SKIP] ${artifactId}: optional, not published" -ForegroundColor Yellow
    }
}

Write-Host ""
Write-Host "Done! Add mavenLocal() to your settings.gradle.kts repositories." -ForegroundColor Cyan