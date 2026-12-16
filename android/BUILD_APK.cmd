@echo off
title Build WalletMe (Android)
echo Membangun APK WalletMe... (sekitar 3-10 menit)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build_apk.ps1"
echo.
pause
