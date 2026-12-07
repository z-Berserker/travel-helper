# ============================================
#  觅行云小游 - 本地一键启动脚本 (Windows)
#  由 start.bat 调用，自动加载 scripts/.env.local
# ============================================

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

Write-Host '============================================' -ForegroundColor Cyan
Write-Host '  觅行云小游 - 本地一键启动' -ForegroundColor Cyan
Write-Host '============================================' -ForegroundColor Cyan
Write-Host ''

# ---------- [1/5] 加载环境变量 ----------
$envFile = Join-Path $PSScriptRoot '.env.local'
if (-not (Test-Path $envFile)) {
    Write-Host '[错误] 未找到 scripts\.env.local' -ForegroundColor Red
    Write-Host '[提示] 请先执行: copy scripts\.env.local.example scripts\.env.local' -ForegroundColor Yellow
    Write-Host '[提示] 然后填入真实密钥值' -ForegroundColor Yellow
    exit 1
}
Get-Content $envFile | ForEach-Object {
    if ($_ -match '^\s*([^#][^=]*)=(.*)$') {
        $name = $matches[1].Trim()
        $value = $matches[2].Trim()
        [Environment]::SetEnvironmentVariable($name, $value, 'Process')
    }
}
if (-not $env:DB_USERNAME) { $env:DB_USERNAME = 'root' }
if (-not $env:DB_HOST) { $env:DB_HOST = 'localhost' }
Write-Host "[1/5] 环境变量已加载  DB_HOST=$($env:DB_HOST)" -ForegroundColor Green
Write-Host ''

# ---------- [2/5] 检查运行环境 ----------
foreach ($cmd in @('java', 'node', 'npm')) {
    if (-not (Get-Command $cmd -ErrorAction SilentlyContinue)) {
        Write-Host "[错误] 未找到 $cmd，请安装并加入 PATH" -ForegroundColor Red
        exit 1
    }
}
Write-Host '[2/5] 运行环境检查通过' -ForegroundColor Green
Write-Host ''

function Test-PortListening($port) {
    $c = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    return ($null -ne $c)
}

# ---------- [3/5] 启动后端 ----------
if (Test-PortListening 8080) {
    Write-Host '[3/5] 后端已在运行（端口 8080），跳过启动' -ForegroundColor Green
} else {
    $jar = Join-Path $root 'backend\target\mxyxy-demo-0.1.0.jar'
    if (-not (Test-Path $jar)) {
        Write-Host '[3/5] 未找到后端 jar，开始构建（约 1-2 分钟）...' -ForegroundColor Yellow
        Push-Location (Join-Path $root 'backend')
        & mvn -s maven-settings.xml -DskipTests package -q
        $code = $LASTEXITCODE
        Pop-Location
        if ($code -ne 0) {
            Write-Host '[错误] 后端构建失败，请检查 Maven 配置' -ForegroundColor Red
            exit 1
        }
    }
    Write-Host '[3/5] 启动后端服务（端口 8080）...' -ForegroundColor Yellow
    Start-Process -FilePath 'java' `
        -ArgumentList '-jar', 'target\mxyxy-demo-0.1.0.jar', '--spring.profiles.active=local' `
        -WorkingDirectory (Join-Path $root 'backend') -WindowStyle Minimized
}
Write-Host ''

# ---------- [4/5] 启动前端 ----------
if (Test-PortListening 5173) {
    Write-Host '[4/5] 前端已在运行（端口 5173），跳过启动' -ForegroundColor Green
} else {
    if (-not (Test-Path (Join-Path $root 'frontend\node_modules\vite\package.json'))) {
        Write-Host '[4/5] 安装前端依赖（约 1-2 分钟）...' -ForegroundColor Yellow
        Push-Location (Join-Path $root 'frontend')
        & npm install
        $code = $LASTEXITCODE
        Pop-Location
        if ($code -ne 0) {
            Write-Host '[错误] 前端依赖安装失败' -ForegroundColor Red
            exit 1
        }
    }
    Write-Host '[4/5] 启动前端服务（端口 5173）...' -ForegroundColor Yellow
    Start-Process -FilePath 'cmd' -ArgumentList '/c', 'npm run dev' `
        -WorkingDirectory (Join-Path $root 'frontend') -WindowStyle Minimized
}
Write-Host ''

# ---------- [5/5] 等待服务就绪 ----------
Write-Host '[5/5] 等待服务就绪...' -ForegroundColor Yellow
$ready = $false
for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Seconds 2
    try {
        $be = (Invoke-WebRequest -Uri 'http://localhost:8080/api/v1/health' -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200
    } catch { $be = $false }
    try {
        $fe = (Invoke-WebRequest -Uri 'http://localhost:5173/' -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200
    } catch { $fe = $false }
    if ($be -and $fe) { $ready = $true; break }
}

if ($ready) {
    Write-Host ''
    Write-Host '============================================' -ForegroundColor Green
    Write-Host '  启动成功！' -ForegroundColor Green
    Write-Host '  前端地址  http://localhost:5173' -ForegroundColor White
    Write-Host '  后端接口  http://localhost:8080' -ForegroundColor White
    Write-Host '  接口文档  http://localhost:8080/doc.html' -ForegroundColor White
    Write-Host '  默认账号  admin / 123456' -ForegroundColor White
    Write-Host '============================================' -ForegroundColor Green
    if (-not $env:SKIP_BROWSER) { Start-Process 'http://localhost:5173/' }
} else {
    Write-Host ''
    Write-Host '[警告] 服务启动超时，请查看 backend\logs\ 下的日志排查' -ForegroundColor Red
    exit 1
}