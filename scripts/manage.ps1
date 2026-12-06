param([string]$cmd = "")

$ErrorActionPreference = 'SilentlyContinue'
$scriptDir = $PSScriptRoot
$root = Split-Path -Parent $scriptDir
Set-Location $root
try { [Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false) } catch { }

$FrontPort = 5173
$BackPort = 8080

$NodeExe = (Get-Command node -ErrorAction SilentlyContinue).Source
if (-not $NodeExe) { $NodeExe = "C:\Program Files\nodejs\node.exe" }

function Is-Listen([int]$port) {
    return [bool](Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)
}
function Get-PortPID([int]$port) {
    return (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty OwningProcess)
}
function Wait-Port([int]$port, [int]$seconds) {
    $deadline = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $deadline) {
        if (Is-Listen $port) { return $true }
        Start-Sleep -Milliseconds 800
    }
    return (Is-Listen $port)
}

function Stop-Service([int]$port, [string]$label) {
    $pids = @(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue | Select-Object -ExpandProperty OwningProcess -Unique)
    $pids = @($pids | Where-Object { $_ })
    if ($pids.Count -eq 0) {
        Write-Host ("  {0} ({1}) 未在运行" -f $label, $port) -ForegroundColor DarkGray
        return
    }
    foreach ($p in $pids) {
        taskkill /PID $p /F 2>$null | Out-Null
    }
    Write-Host ("  已停止 {0} ({1}) -> PID {2}" -f $label, $port, ($pids -join ',')) -ForegroundColor Green
}

function Start-Frontend {
    if (Is-Listen $FrontPort) {
        Write-Host ("  前端已在运行 ({0})" -f $FrontPort) -ForegroundColor Yellow
        return $true
    }
    Write-Host "  启动前端（Vite，监听 0.0.0.0）..." -ForegroundColor Cyan
    & $NodeExe "$scriptDir\start-frontend-detached.mjs" $FrontPort | Out-Host
    return (Wait-Port $FrontPort 20)
}

function Start-Backend {
    if (Is-Listen $BackPort) {
        Write-Host ("  后端已在运行 ({0})" -f $BackPort) -ForegroundColor Yellow
        return $true
    }
    $jar = Join-Path $root "backend\target\mxyxy-demo-0.1.0.jar"
    if (-not (Test-Path $jar)) {
        Write-Host "  未找到后端 jar，先打包..." -ForegroundColor Yellow
        & $NodeExe "$scriptDir\build-backend.mjs" | Out-Host
    }
    Write-Host "  启动后端（profile local,obs）..." -ForegroundColor Cyan
    & $NodeExe "$scriptDir\start-backend-detached.mjs" "local,obs" | Out-Host
    return (Wait-Port $BackPort 20)
}

function Start-All {
    Write-Host "启动全部..." -ForegroundColor Cyan
    Start-Backend | Out-Null
    Start-Frontend | Out-Null
    Show-Status
}

function Stop-All {
    Write-Host "停止全部..." -ForegroundColor Cyan
    Stop-Service $FrontPort "前端"
    Stop-Service $BackPort "后端"
}

function Build-Backend {
    if (Is-Listen $BackPort) {
        Write-Host "  后端正在运行，jar 被占用无法覆盖，请先停止后端。" -ForegroundColor Yellow
        return
    }
    Write-Host "  重新打包后端..." -ForegroundColor Cyan
    & $NodeExe "$scriptDir\build-backend.mjs" | Out-Host
}

function Get-LanIPs {
    return @(Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue | Where-Object {
        $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' -and
        $_.InterfaceAlias -notmatch 'VMware|Loopback|vEthernet|VirtualBox|Hyper-V'
    } | Select-Object -ExpandProperty IPAddress -Unique)
}

function Show-Address {
    Write-Host ""
    Write-Host "本机访问：" -ForegroundColor Cyan
    Write-Host ("  http://localhost:{0}" -f $FrontPort)
    $ips = Get-LanIPs
    if ($ips.Count -gt 0) {
        Write-Host "好友访问（同一 WiFi/热点）：" -ForegroundColor Cyan
        foreach ($ip in $ips) { Write-Host ("  http://{0}:{1}" -f $ip, $FrontPort) -ForegroundColor Yellow }
    }
    Write-Host ""
}

function Show-Status {
    Write-Host ""
    Write-Host "======== 服务状态 ========" -ForegroundColor Cyan
    if (Is-Listen $BackPort) {
        Write-Host ("  后端 8080：运行中 (PID {0})" -f (Get-PortPID $BackPort)) -ForegroundColor Green
    } else {
        Write-Host "  后端 8080：已停止" -ForegroundColor Red
    }
    if (Is-Listen $FrontPort) {
        Write-Host ("  前端 5173：运行中 (PID {0})" -f (Get-PortPID $FrontPort)) -ForegroundColor Green
    } else {
        Write-Host "  前端 5173：已停止" -ForegroundColor Red
    }
    if (Is-Listen $BackPort) {
        try {
            $r = Invoke-WebRequest ("http://localhost:{0}/api/v1/health" -f $BackPort) -UseBasicParsing -TimeoutSec 4
            Write-Host ("  后端健康：{0}" -f $r.Content) -ForegroundColor Green
        } catch {
            Write-Host "  后端健康：不可达" -ForegroundColor Yellow
        }
    }
    Write-Host "==========================" -ForegroundColor Cyan
    Write-Host ""
}

function Open-Page {
    if (-not (Is-Listen $FrontPort)) {
        Write-Host "  前端未启动，请先启动前端。" -ForegroundColor Yellow
        return
    }
    Start-Process ("http://localhost:{0}" -f $FrontPort)
    Write-Host "  已在浏览器打开页面" -ForegroundColor Green
}

function Show-Menu {
    Write-Host ""
    Write-Host "============ 文旅Demo 控制台 ============" -ForegroundColor Cyan
    Write-Host "  1. 启动全部（后端 + 前端）"
    Write-Host "  2. 停止全部"
    Write-Host "  3. 启动后端"
    Write-Host "  4. 停止后端"
    Write-Host "  5. 启动前端"
    Write-Host "  6. 停止前端"
    Write-Host "  7. 查看状态"
    Write-Host "  8. 重新打包后端（需先停后端）"
    Write-Host "  9. 打开页面"
    Write-Host " 10. 查看访问/分享地址"
    Write-Host "  0. 退出"
    Write-Host "========================================" -ForegroundColor Cyan
}

# ---- 命令行直接执行（可脚本化 / 供 .bat 传参） ----
if ($cmd) {
    switch ($cmd.ToLower()) {
        'start-all'   { Start-All }
        'stop-all'    { Stop-All }
        'start-back'  { Start-Backend | Out-Null; Show-Status }
        'stop-back'   { Stop-Service $BackPort '后端' }
        'start-front' { Start-Frontend | Out-Null; Show-Status }
        'stop-front'  { Stop-Service $FrontPort '前端' }
        'status'      { Show-Status }
        'build'       { Build-Backend }
        'open'        { Open-Page }
        'address'     { Show-Address }
        default       { Write-Host ("未知命令: {0}" -f $cmd) -ForegroundColor Red }
    }
    exit
}

# ---- 交互式菜单 ----
while ($true) {
    Show-Menu
    $choice = Read-Host "请输入编号"
    if ($choice -eq '0') { break }
    switch ($choice) {
        '1'  { Start-All }
        '2'  { Stop-All }
        '3'  { Start-Backend | Out-Null; Show-Status }
        '4'  { Stop-Service $BackPort '后端' }
        '5'  { Start-Frontend | Out-Null; Show-Status }
        '6'  { Stop-Service $FrontPort '前端' }
        '7'  { Show-Status }
        '8'  { Build-Backend }
        '9'  { Open-Page }
        '10' { Show-Address }
        default { Write-Host "无效编号" -ForegroundColor Red }
    }
}