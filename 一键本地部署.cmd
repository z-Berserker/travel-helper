@echo off
powershell -ExecutionPolicy Bypass -NoProfile -File "%~dp0scripts\deploy-local.ps1"
if errorlevel 1 pause
