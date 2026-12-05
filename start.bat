@echo off
REM ============================================
REM  文旅Demo 本地启动脚本 (Windows)
REM  自动加载 scripts/.env.local 环境变量
REM ============================================

setlocal

REM 加载 .env.local
if not exist "%~dp0scripts\.env.local" (
    echo [错误] 未找到 scripts\.env.local
    echo [提示] 请先复制: copy scripts\.env.local.example scripts\.env.local
    echo [提示] 然后填入真实密钥值
    exit /b 1
)

for /f "usebackq tokens=1,* delims==" %%a in ("%~dp0scripts\.env.local") do (
    REM 跳过注释行和空行
    echo %%a | findstr /r "^#" >nul
    if errorlevel 1 (
        if not "%%a"=="" set "%%a=%%b"
    )
)

echo [OK] 环境变量已加载
echo   AMAP_KEY=%AMAP_KEY:~0,8%...
echo   MEITUAN_TOKEN=%MEITUAN_TOKEN:~0,8%...
echo   DB_HOST=%DB_HOST%

REM 启动后端
echo.
echo [启动] 后端服务 (端口8080)...
cd /d "%~dp0backend"
call mvnw.cmd spring-boot:run

endlocal
