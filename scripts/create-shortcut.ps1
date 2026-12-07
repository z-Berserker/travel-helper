$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$shell = New-Object -ComObject WScript.Shell
$nodeCommand = Get-Command node -ErrorAction SilentlyContinue
if (-not $nodeCommand) {
    Write-Host "未找到 node，请先安装 Node.js 20 或更高版本" -ForegroundColor Yellow
    exit 1
}
$nodeExe = $nodeCommand.Source

# 传统模式：本地文件存储
$launcher = Join-Path $root "scripts\launch-demo.mjs"
$lnkPath = Join-Path $root "一键启动并打开文旅Demo.lnk"
$shortcut = $shell.CreateShortcut($lnkPath)
$shortcut.TargetPath = $nodeExe
$shortcut.Arguments = "`"$launcher`""
$shortcut.WorkingDirectory = $root
$shortcut.WindowStyle = 7
$shortcut.IconLocation = "$env:SystemRoot\System32\shell32.dll,13"
$shortcut.Description = "传统模式（本地存储）启动后端与前端并打开文旅 Demo 网站"
$shortcut.Save()

# OBS 模式：华为云对象存储
$obsLauncher = Join-Path $root "scripts\launch-demo-obs.mjs"
$obsLnkPath = Join-Path $root "双击启动文旅Demo-OBS模式.lnk"
$obsShortcut = $shell.CreateShortcut($obsLnkPath)
$obsShortcut.TargetPath = $nodeExe
$obsShortcut.Arguments = "`"$obsLauncher`""
$obsShortcut.WorkingDirectory = $root
$obsShortcut.WindowStyle = 7
$obsShortcut.IconLocation = "$env:SystemRoot\System32\shell32.dll,14"
$obsShortcut.Description = "OBS 模式（华为云对象存储）启动后端与前端并打开文旅 Demo 网站"
$obsShortcut.Save()

$urlPath = Join-Path $root "打开文旅Demo网站.url"
$lines = @(
    "[InternetShortcut]",
    "URL=http://localhost:5173/",
    "IconIndex=0"
)
Set-Content -Path $urlPath -Value $lines -Encoding ASCII

Write-Host "shortcuts updated"
