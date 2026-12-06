# 停止本项目的本地服务（后端 8080 / 前端 5173）
$ErrorActionPreference = 'SilentlyContinue'

function Stop-ByPort($port, $label) {
    $pids = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue |
            Select-Object -ExpandProperty OwningProcess -Unique
    if (-not $pids) {
        Write-Host "  $label($port) 未在运行" -ForegroundColor DarkGray
        return
    }
    foreach ($p in $pids) {
        $proc = Get-Process -Id $p -ErrorAction SilentlyContinue
        $name = if ($proc) { $proc.ProcessName } else { 'unknown' }
        taskkill /PID $p /F 2>$null | Out-Null
        Write-Host "  已停止 $label($port) → PID $p ($name)" -ForegroundColor Green
    }
}

Write-Host ''
Write-Host '停止本地服务…' -ForegroundColor Cyan
Stop-ByPort 5173 '前端'
Stop-ByPort 8080 '后端'
Write-Host '完成（MySQL 3306 未动，需要一并停止请到服务管理器操作）' -ForegroundColor DarkGray
Write-Host ''
