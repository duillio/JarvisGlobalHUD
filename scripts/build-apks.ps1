$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$env:JAVA_HOME = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { "C:\Users\User\.jdks\temurin-17" }
$env:ANDROID_HOME = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }

Push-Location $root
try {
    & .\gradlew.bat :shared:test :watchface:assembleDebug :wear-companion:assembleDebug :mobile-companion:assembleDebug --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "Gradle build falhou." }

    New-Item -ItemType Directory -Force -Path "$root\dist" | Out-Null
    Copy-Item "$root\watchface\build\outputs\apk\debug\watchface-debug.apk" "$root\dist\JarvisGlobalHUD-WatchFace.apk" -Force
    Copy-Item "$root\wear-companion\build\outputs\apk\debug\wear-companion-debug.apk" "$root\dist\JarvisGlobalHUD-WearCompanion.apk" -Force
    Copy-Item "$root\mobile-companion\build\outputs\apk\debug\mobile-companion-debug.apk" "$root\dist\JarvisGlobalHUD-MobileCompanion.apk" -Force

    Get-ChildItem "$root\dist\*.apk" | Format-Table Name, Length, LastWriteTime
} finally {
    Pop-Location
}
