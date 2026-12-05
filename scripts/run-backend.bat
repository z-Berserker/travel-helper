@echo off
setlocal
cd /d "%~dp0..\backend"
for /f "usebackq tokens=1,* delims==" %%a in ("%~dp0.env.local") do (
    echo %%a | findstr /r "^#" >nul
    if errorlevel 1 (
        if not "%%a"=="" set "%%a=%%b"
    )
)
java -jar target\mxyxy-demo-0.1.0.jar --spring.profiles.active=local