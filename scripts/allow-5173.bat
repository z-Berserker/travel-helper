@echo off
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0allow-5173.ps1"
echo.
echo If a UAC prompt appeared, click YES.
pause