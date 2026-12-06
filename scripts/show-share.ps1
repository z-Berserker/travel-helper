# Show the current shareable URL (LAN / phone hotspot)
$ErrorActionPreference = 'SilentlyContinue'
Write-Host "==== Wenlv Demo - Share Address ====" -ForegroundColor Cyan
Write-Host ""

$ips = Get-NetIPAddress -AddressFamily IPv4 | Where-Object {
    $_.IPAddress -notlike '127.*' -and
    $_.IPAddress -notlike '169.254.*' -and
    $_.InterfaceAlias -notmatch 'VMware|Loopback|vEthernet|VirtualBox|Hyper-V'
}

if (-not $ips) {
    Write-Host "No LAN IPv4 found. Are you connected to WiFi / hotspot?" -ForegroundColor Red
}
foreach ($ip in $ips) {
    Write-Host ("  {0,-24} {1}" -f $ip.InterfaceAlias, ("http://" + $ip.IPAddress + ":5173")) -ForegroundColor Yellow
}

Write-Host ""
$listen = Get-NetTCPConnection -LocalPort 5173 -State Listen
if ($listen) {
    Write-Host ("Frontend 5173 : LISTENING (" + (($listen.LocalAddress | Select-Object -Unique) -join ',') + ")") -ForegroundColor Green
} else {
    Write-Host "Frontend 5173 : NOT running - run 'npm run dev' first" -ForegroundColor Red
}

try {
    $h = Invoke-WebRequest "http://127.0.0.1:5173/api/v1/health" -UseBasicParsing -TimeoutSec 5
    Write-Host ("Backend health: " + $h.Content) -ForegroundColor Green
} catch {
    Write-Host "Backend health: UNREACHABLE - make sure backend is running" -ForegroundColor Red
}

Write-Host ""
Write-Host "Send an http://IP:5173 address above to your friend." -ForegroundColor Cyan
Write-Host "Your friend must connect to the SAME phone hotspot." -ForegroundColor Cyan