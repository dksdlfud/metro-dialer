$ErrorActionPreference = "Continue"

Write-Host "==============================================" -ForegroundColor Cyan
Write-Host "  MetroDialer - Pixel 5 Emulator Launcher" -ForegroundColor Cyan
Write-Host "==============================================" -ForegroundColor Cyan

# Map Z: to UserProfile so QEMU/emulator never chokes on Korean path characters
if (-not (Test-Path "Z:\")) {
    Write-Host "[1/4] Mapping virtual ASCII drive Z: -> $env:USERPROFILE"
    subst Z: "$env:USERPROFILE"
}

$avdTmp = "Z:\.gemini\antigravity\scratch\metro-dialer\.avd_ascii"
New-Item -ItemType Directory -Force -Path $avdTmp | Out-Null
Set-Content -Encoding ASCII -Path "$avdTmp\Pixel_5.ini" -Value @"
avd.ini.encoding=UTF-8
path=Z:\.android\avd\Pixel_5.avd
path.rel=avd\Pixel_5.avd
target=android-37.0
"@

$env:ANDROID_SDK_ROOT = "Z:\AppData\Local\Android\Sdk"
$env:ANDROID_HOME = "Z:\AppData\Local\Android\Sdk"
$env:ANDROID_AVD_HOME = $avdTmp
$env:ANDROID_USER_HOME = "Z:\.android"
$env:TEMP = "Z:\AppData\Local\Temp"
$env:TMP = "Z:\AppData\Local\Temp"

$emu = "Z:\AppData\Local\Android\Sdk\emulator\emulator.exe"
$adb = "Z:\AppData\Local\Android\Sdk\platform-tools\adb.exe"
$apk = "Z:\.gemini\antigravity\scratch\metro-dialer\app\build\outputs\apk\debug\app-debug.apk"
$sysdir = "Z:\AppData\Local\Android\Sdk\system-images\android-37.0\google_apis\x86_64"

Write-Host "[2/4] Launching Pixel 5 Emulator window..."
Start-Process -FilePath $emu -ArgumentList @(
    "-avd", "Pixel_5",
    "-sysdir", $sysdir,
    "-no-skin",
    "-no-snapshot-load",
    "-gpu", "swiftshader_indirect",
    "-no-boot-anim"
)

Write-Host "[3/4] Waiting for Android to finish booting (approx. 40~60s)..."
& $adb wait-for-device
for ($i = 0; $i -lt 90; $i++) {
    $boot = (& $adb shell getprop sys.boot_completed 2>$null)
    if ($boot -and $boot.Trim() -eq "1") { break }
    Start-Sleep -Seconds 2
}

Write-Host "[4/4] Installing and launching MetroDialer v2..." -ForegroundColor Green
& $adb shell svc power stayon true
& $adb shell wm dismiss-keyguard
& $adb install -r $apk
& $adb shell am start -n com.metrodialer.app/.MainActivity

Write-Host ""
Write-Host "Done! MetroDialer is now running on Pixel 5." -ForegroundColor Green
Write-Host "(Tip: Close the emulator window when finished; run 'subst Z: /D' to unmap Z:)" -ForegroundColor DarkGray
Start-Sleep -Seconds 3
