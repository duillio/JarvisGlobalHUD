param(
    [string]$WatchSerial = "",
    [string]$PhoneSerial = "",
    [string]$DistDir = "$PSScriptRoot\..\dist"
)

$ErrorActionPreference = "Stop"
$adb = if (Get-Command adb -ErrorAction SilentlyContinue) { "adb" } elseif (Test-Path "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe") { "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" } else { throw "ADB nao encontrado." }

Write-Host "=== Dispositivos ADB detectados ===" -ForegroundColor Cyan
& $adb devices -l

if (-not $WatchSerial -and -not $PhoneSerial) {
    Write-Host "`nUso seguro (informe o serial exato para evitar instalar no dispositivo errado):" -ForegroundColor Yellow
    Write-Host "  .\scripts\install-windows.ps1 -WatchSerial <SERIAL_WATCH8> -PhoneSerial <SERIAL_S25>" -ForegroundColor White
    exit 0
}

if ($WatchSerial) {
    $wfApk = Join-Path $DistDir "JarvisGlobalHUD-WatchFace.apk"
    $wearApk = Join-Path $DistDir "JarvisGlobalHUD-WearCompanion.apk"
    if (-not (Test-Path $wfApk) -or -not (Test-Path $wearApk)) { throw "APKs de Watch nao encontrados em $DistDir" }
    Write-Host "`nInstalando Watch Face no Galaxy Watch 8 ($WatchSerial)..." -ForegroundColor Green
    & $adb -s $WatchSerial install -r $wfApk
    Write-Host "Instalando Wear Companion no Galaxy Watch 8 ($WatchSerial)..." -ForegroundColor Green
    & $adb -s $WatchSerial install -r $wearApk
}

if ($PhoneSerial) {
    $mobApk = Join-Path $DistDir "JarvisGlobalHUD-MobileCompanion.apk"
    if (-not (Test-Path $mobApk)) { throw "APK Mobile nao encontrado em $DistDir" }
    Write-Host "`nInstalando Mobile Companion no Galaxy S25 Ultra ($PhoneSerial)..." -ForegroundColor Green
    & $adb -s $PhoneSerial install -r $mobApk
}

Write-Host "`nInstalacao concluida com sucesso!" -ForegroundColor Cyan
