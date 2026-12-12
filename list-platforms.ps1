$src = 'C:\Users\lexxe\AppData\Local\Android\Sdk\cmdline-tools'
$dst = 'C:\Users\lexxe\AppData\Local\Android\Sdk\cmdline-tools\latest'

if (Test-Path $dst) { Remove-Item $dst -Recurse -Force }
Move-Item $src $dst

& 'C:\Users\lexxe\AppData\Local\Android\Sdk\cmdline-tools\latest\bin\sdkmanager.bat' --list | Select-String 'platforms;android-'