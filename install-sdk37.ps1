$url = 'https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip'
$out = 'C:\Users\lexxe\AppData\Local\Android\Sdk\cmdline-tools.zip'
$sdkDir = 'C:\Users\lexxe\AppData\Local\Android\Sdk'

Write-Host 'Downloading cmdline-tools...' -ForegroundColor Cyan
try {
    Invoke-WebRequest -Uri $url -OutFile $out -TimeoutSec 300
    Write-Host 'Download complete' -ForegroundColor Green
} catch {
    Write-Host 'Download failed:' $_.Exception.Message -ForegroundColor Red
    exit 1
}

Write-Host 'Extracting...' -ForegroundColor Cyan
try {
    Expand-Archive -Path $out -DestinationPath "$sdkDir\cmdline-tools-temp" -Force
    if (Test-Path "$sdkDir\cmdline-tools") {
        Remove-Item "$sdkDir\cmdline-tools" -Recurse -Force
    }
    Move-Item "$sdkDir\cmdline-tools-temp\cmdline-tools" "$sdkDir\cmdline-tools" -Force
    Remove-Item "$sdkDir\cmdline-tools-temp" -Recurse -Force
    Remove-Item $out -Force
    Write-Host 'cmdline-tools installed' -ForegroundColor Green
} catch {
    Write-Host 'Extract failed:' $_.Exception.Message -ForegroundColor Red
    exit 1
}

Write-Host 'Installing platform 37...' -ForegroundColor Cyan
$sm = "$sdkDir\cmdline-tools\bin\sdkmanager.bat"
& $sm "platforms;android-37" "build-tools;34.0.0" | ForEach-Object { Write-Host $_ }
if ($LASTEXITCODE -eq 0) {
    Write-Host 'Platform 37 installed successfully' -ForegroundColor Green
} else {
    Write-Host 'Platform installation failed' -ForegroundColor Red
    exit 1
}