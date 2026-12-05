$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot

Write-Host ''
Write-Host '============================================' -ForegroundColor Cyan
Write-Host '   mxyxy-demo - Local Deploy' -ForegroundColor Cyan
Write-Host '============================================' -ForegroundColor Cyan
Write-Host ''

# Environment
# JDK：只在硬编码路径确实存在时才覆盖，否则沿用系统 PATH 里的 java（避免设错 JAVA_HOME）
$jdk17 = 'C:\Program Files\Microsoft\jdk-17.0.14.7-hotspot'
if (Test-Path $jdk17) { $env:JAVA_HOME = $jdk17 }
if ($env:JAVA_HOME) { $env:PATH = "$env:JAVA_HOME\bin;$env:PATH" }
# Maven：不强制写死路径；机器上没有 mvn 时，打包会回退到 scripts/build-backend.mjs
$mavenHome = Join-Path (Split-Path -Parent (Split-Path -Parent $root)) 'apache-maven-3.9.16'
if (Test-Path (Join-Path $mavenHome 'bin')) { $env:PATH = "$mavenHome\bin;$env:PATH" }

$env:DB_PASSWORD = '123456'
$env:DB_HOST = 'localhost'

# 载入本机密钥（scripts/.env*.local 都被 gitignore，缺失则跳过）
foreach ($f in @('.env.local', '.env.cloud.local')) {
    $p = Join-Path $PSScriptRoot $f
    if (Test-Path $p) {
        foreach ($line in Get-Content $p) {
            if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
                $v = $Matches[2].Trim().Trim('"')
                if ($v) { Set-Item -Path "env:$($Matches[1])" -Value $v }
            }
        }
    }
}
# 会话可能注入 PORT/SERVER__PORT，Spring 会误当成服务端口
Remove-Item Env:SERVER__PORT -ErrorAction SilentlyContinue
Remove-Item Env:PORT -ErrorAction SilentlyContinue

# 有 OBS 凭据才启用 obs profile，否则 AI 图片上传会 500
$profiles = 'local'
if ($env:OBS_AK) { $profiles = 'local,obs' }

$jar = Join-Path $root 'backend\target\mxyxy-demo-0.1.0.jar'
$backendDir = Join-Path $root 'backend'
$frontendDir = Join-Path $root 'frontend'

function Test-PortListening($port) {
    $c = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    return ($null -ne $c)
}

function Test-HttpOk($url) {
    try {
        $r = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 3
        return ($r.StatusCode -eq 200)
    } catch {
        return $false
    }
}

# [1/5] Build backend
if (-not (Test-Path $jar)) {
    Write-Host '[1/5] Building backend (1-2 min)...' -ForegroundColor Yellow
    $built = $false
    if (Get-Command mvn -ErrorAction SilentlyContinue) {
        Push-Location $backendDir
        & mvn -s maven-settings.xml -DskipTests package -q 2>&1 | Out-Null
        $built = ($LASTEXITCODE -eq 0)
        Pop-Location
    }
    if (-not $built) {
        # 常见情况：mvn 不在 PATH，只有 IDEA 内置 Maven。用 classworlds 启动器打包
        Write-Host '      mvn not available, using scripts/build-backend.mjs' -ForegroundColor DarkGray
        & node (Join-Path $root 'scripts\build-backend.mjs')
        $built = ($LASTEXITCODE -eq 0)
    }
    if (-not $built -or -not (Test-Path $jar)) {
        Write-Host '[ERROR] Backend build failed' -ForegroundColor Red
        Write-Host '        Try manually: node scripts\build-backend.mjs' -ForegroundColor Gray
        exit 1
    }
    Write-Host '[1/5] Backend build done' -ForegroundColor Green
} else {
    Write-Host '[1/5] Backend jar ready' -ForegroundColor Green
}

# [2/5] Start backend
if (Test-PortListening 8080) {
    Write-Host '[2/5] Backend already running, skip' -ForegroundColor Green
} else {
    Write-Host '[2/5] Starting backend (port 8080)...' -ForegroundColor Yellow
    Start-Process -FilePath 'java' `
        -ArgumentList '-jar', 'target\mxyxy-demo-0.1.0.jar', "--spring.profiles.active=$profiles" `
        -WorkingDirectory $backendDir -WindowStyle Minimized
}

# [3/5] Frontend deps
$vitePath = Join-Path $frontendDir 'node_modules\vite'
if (-not (Test-Path $vitePath)) {
    Write-Host '[3/5] Installing frontend deps (1-2 min)...' -ForegroundColor Yellow
    Push-Location $frontendDir
    & npm install --silent 2>&1 | Out-Null
    Pop-Location
    Write-Host '[3/5] Frontend deps installed' -ForegroundColor Green
} else {
    Write-Host '[3/5] Frontend deps ready' -ForegroundColor Green
}

# [4/5] Start frontend
if (Test-PortListening 5173) {
    Write-Host '[4/5] Frontend already running, skip' -ForegroundColor Green
} else {
    Write-Host '[4/5] Starting frontend (port 5173)...' -ForegroundColor Yellow
    Start-Process -FilePath 'cmd' `
        -ArgumentList '/c', 'npm run dev' `
        -WorkingDirectory $frontendDir -WindowStyle Minimized
}

# [5/5] Wait for ready
Write-Host '[5/5] Waiting for services...' -ForegroundColor Yellow
$ready = $false
for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Seconds 2
    $be = Test-HttpOk 'http://localhost:8080/api/v1/health'
    $fe = Test-HttpOk 'http://localhost:5173/'
    if ($be -and $fe) { $ready = $true; break }
    if ($i % 5 -eq 4) { Write-Host "  waiting... backend:$be frontend:$fe" -ForegroundColor DarkGray }
}

if ($ready) {
    Write-Host ''
    Write-Host '============================================' -ForegroundColor Green
    Write-Host '  Deploy success!' -ForegroundColor Green
    Write-Host '  Backend API:  http://localhost:8080' -ForegroundColor White
    Write-Host '  Frontend:     http://localhost:5173' -ForegroundColor White
    Write-Host '============================================' -ForegroundColor Green
    Write-Host ''
    Start-Process 'http://localhost:5173/'
} else {
    Write-Host ''
    Write-Host '[WARN] Service startup timeout' -ForegroundColor Red
    Write-Host "  Backend log: $backendDir\logs\mxyxy-demo.log" -ForegroundColor Gray
    exit 1
}
