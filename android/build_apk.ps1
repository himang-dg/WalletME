# Build APK WalletMe (Android) - Himang_dg
# Pakai: klik dua kali BUILD_APK.cmd, atau: powershell -ExecutionPolicy Bypass -File build_apk.ps1
# Butuh JDK 17 + Android SDK. Lokasi default di bawah bisa diganti lewat variabel WALLETME_TOOLS.
$ErrorActionPreference = "Continue"
$toolsDir = if ($env:WALLETME_TOOLS) { $env:WALLETME_TOOLS } else { "$env:USERPROFILE\AndroidBuildTools" }
$project  = Split-Path -Parent $MyInvocation.MyCommand.Path
$log      = Join-Path $project "build_log.txt"

if (Test-Path "$toolsDir\jdk17") { $env:JAVA_HOME = "$toolsDir\jdk17"; $env:Path = "$toolsDir\jdk17\bin;" + $env:Path }
if (Test-Path "$toolsDir\android-sdk") {
    $env:ANDROID_HOME = "$toolsDir\android-sdk"; $env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
    Set-Content -Path (Join-Path $project "local.properties") -Value ("sdk.dir=" + ($env:ANDROID_HOME -replace '\\','\\'))
}
$gradle = if (Test-Path "$toolsDir\gradle\bin\gradle.bat") { "$toolsDir\gradle\bin\gradle.bat" } else { Join-Path $project "gradlew.bat" }

Set-Location $project
Write-Host "== Build RELEASE =="
& $gradle assembleRelease --no-daemon --console=plain *> $log
$apk = Join-Path $project "app\build\outputs\apk\release\app-release.apk"
$compileFailed = Select-String -Path $log -Pattern "(Kotlin|Resources|Manifest|Ksp|Java\w*) FAILED" -Quiet
if (!(Test-Path $apk) -and !$compileFailed) {
    Write-Host "Release gagal, mencoba DEBUG..."
    & $gradle assembleDebug --no-daemon --console=plain *>> $log
    $apk = Join-Path $project "app\build\outputs\apk\debug\app-debug.apk"
}
if (Test-Path $apk) {
    $final = Join-Path $project "WalletMe-v2.0.1.apk"
    Copy-Item $apk $final -Force
    Add-Content $log "`nBUILD_RESULT=OK $final"
    Write-Host "BERHASIL: $final"
} else {
    Add-Content $log "`nBUILD_RESULT=FAILED"
    Write-Host "GAGAL - lihat build_log.txt"
}
