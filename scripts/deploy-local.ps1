$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot

Write-Host ''
Write-Host '============================================' -ForegroundColor Cyan
Write-Host '   mxyxy-demo - Local Deploy' -ForegroundColor Cyan
Write-Host '============================================' -ForegroundColor Cyan
Write-Host ''

# Environment
$env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-17.0.14.7-hotspot'
$mavenHome = Join-Path (Split-Path -Parent (Split-Path -Parent $root)) 'apache-maven-3.9.16'
$env:PATH = "$env:JAVA_HOME\bin;$mavenHome\bin;$env:PATH"
$env:DB_PASSWORD = '123456'
$env:DB_HOST = 'localhost'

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
    Push-Location $backendDir
    & mvn -s maven-settings.xml -DskipTests package -q 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) {
        Write-Host '[ERROR] Backend build failed' -ForegroundColor Red
        Pop-Location
        exit 1
    }
    Pop-Location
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
        -ArgumentList '-jar', 'target\mxyxy-demo-0.1.0.jar', '--spring.profiles.active=local' `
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
