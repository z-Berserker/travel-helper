$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$mysql = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
$envFile = Join-Path $PSScriptRoot ".env.local"

if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        if ($_ -match '^\s*([^#][^=]*)=(.*)$') {
            [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), "Process")
        }
    }
}

if (-not $env:DB_PASSWORD) {
    Write-Host "请先在 scripts/.env.local 中配置 DB_PASSWORD" -ForegroundColor Yellow
    exit 1
}

$files = @(
    "sql\01_create_user_db.sql",
    "sql\02_create_tourism_db.sql",
    "sql\03_seed_attractions.sql"
)

foreach ($file in $files) {
    $path = Join-Path $root $file
    Write-Host "执行 $file" -ForegroundColor Green
    Get-Content $path -Encoding UTF8 | & $mysql -uroot --default-character-set=utf8mb4
    if ($LASTEXITCODE -ne 0) {
        Write-Host "执行失败：$file" -ForegroundColor Red
        exit $LASTEXITCODE
    }
}

Write-Host "数据库初始化完成" -ForegroundColor Green