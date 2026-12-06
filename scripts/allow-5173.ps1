# Allow inbound TCP 5173 on ALL network profiles (Public/Private/Domain).
# Needs admin; auto-elevates via UAC.
$admin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $admin) {
    Start-Process powershell -Verb RunAs -ArgumentList @('-NoProfile','-ExecutionPolicy','Bypass','-File', ('"' + $PSCommandPath + '"'))
    exit
}
New-NetFirewallRule -DisplayName "Wenlv Vite 5173" -Direction Inbound -Protocol TCP -LocalPort 5173 -Action Allow -Profile Any -ErrorAction SilentlyContinue | Out-Null
Write-Host "Firewall rule for TCP 5173 added (All profiles)." -ForegroundColor Green
Start-Sleep -Seconds 3