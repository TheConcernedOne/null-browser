$url = 'https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip'
$out = 'C:\Users\lexxe\AppData\Local\Android\Sdk\cmdline-tools.zip'
$sdkDir = 'C:\Users\lexxe\AppData\Local\Android\Sdk'

Write-Host 'Downloading cmdline-tools (with retries)...' -ForegroundColor Cyan

$maxRetries = 3
$retryDelay = 30

for ($i = 1; $i -le $maxRetries; $i++) {
    try {
        Write-Host "Attempt $i of $maxRetries..." -ForegroundColor Yellow
        $webClient = New-Object System.Net.WebClient
        $webClient.Headers.Add('User-Agent', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36')
        $webClient.DownloadFile($url, $out)
        Write-Host 'Download complete' -ForegroundColor Green
        break
    } catch {
        Write-Host "Attempt $i failed: $($_.Exception.Message)" -ForegroundColor Red
        if ($i -eq $maxRetries) {
            Write-Host 'All download attempts failed' -ForegroundColor Red
            exit 1
        }
        Start-Sleep -Seconds $retryDelay
    }
}

Write-Host 'Extracting...' -ForegroundColor Cyan
try {
    if (Test-Path "$sdkDir\cmdline-tools") {
        Remove-Item "$sdkDir\cmdline-tools" -Recurse -Force -ErrorAction SilentlyContinue
    }
    Expand-Archive -Path $out -DestinationPath "$sdkDir\cmdline-tools-temp" -Force
    Move-Item "$sdkDir\cmdline-tools-temp\cmdline-tools" "$sdkDir\cmdline-tools" -Force
    Remove-Item "$sdkDir\cmdline-tools-temp" -Recurse -Force -ErrorAction SilentlyContinue
    Remove-Item $out -Force -ErrorAction SilentlyContinue
    Write-Host 'cmdline-tools installed' -ForegroundColor Green
} catch {
    Write-Host 'Extract failed:' $_.Exception.Message -ForegroundColor Red
    exit 1
}

Write-Host 'Installing platform 37...' -ForegroundColor Cyan
$sm = "$sdkDir\cmdline-tools\bin\sdkmanager.bat"
& $sm --sdk_root=$sdkDir "platforms;android-37" "build-tools;34.0.0" | ForEach-Object { Write-Host $_ }
if ($LASTEXITCODE -eq 0) {
    Write-Host 'Platform 37 installed successfully' -ForegroundColor Green
} else {
    Write-Host 'Platform installation failed' -ForegroundColor Red
    exit 1
}

Write-Host 'Verifying installation...' -ForegroundColor Cyan
if (Test-Path "$sdkDir\platforms\android-37") {
    Write-Host 'Platform 37 verified at platforms/android-37' -ForegroundColor Green
} else {
    Write-Host 'Platform 37 not found' -ForegroundColor Red
    exit 1
}