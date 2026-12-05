@echo off
setlocal
cd /d "%~dp0..\backend"
for /f "usebackq tokens=1,* delims==" %%a in ("%~dp0.env.local") do (
    echo %%a | findstr /r "^#" >nul
    if errorlevel 1 (
        if not "%%a"=="" set "%%a=%%b"
    )
)
if not exist "%~dp0..\backend\logs" mkdir "%~dp0..\backend\logs"
java -jar target\mxyxy-demo-0.1.0.jar --spring.profiles.active=local >> "%~dp0..\backend\logs\console.log" 2>&1