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

# 修复 PowerShell 5.x 管道编码问题：
# $OutputEncoding 默认 ASCII，管道传中文给外部程序会丢失成 ?
# 必须设为 UTF-8，中文才能正确通过管道传给 mysql 客户端
$OutputEncoding = [System.Text.Encoding]::UTF8
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

# SQL 文件执行顺序（按依赖关系排列）
$files = @(
    "sql\01_create_user_db.sql",
    "sql\02_create_tourism_db.sql",
    "sql\03_hotel_extend.sql",
    "sql\03_seed_attractions.sql",
    "sql\04_hotel_enhance.sql",
    "sql\04_import_5a_attractions.sql",
    "sql\05_update_5a_covers.sql",
    "sql\06_backfill_province.sql",
    "sql\07_real_hotels.sql",
    "sql\08_meituan_prices.sql",
    "sql\09_fix_hotel_calendar_reviews.sql",
    "sql\10_crowd_data.sql",
    "sql\11_trip_collaboration.sql",
    "sql\12_expense.sql",
    "sql\13_import_4a_attractions.sql",
    "sql\14_import_3a_attractions.sql"
)

# 先清除含乱码数据的旧库，确保干净重建
Write-Host "DROP 旧数据库（清除乱码数据）..." -ForegroundColor Yellow
$dropSql = "DROP DATABASE IF EXISTS `wenlv_tourism`; DROP DATABASE IF EXISTS `wenlv_user_info`;"
& $mysql -uroot -p$env:DB_PASSWORD --default-character-set=utf8mb4 -e $dropSql 2>$null
if ($LASTEXITCODE -ne 0) {
    Write-Host "DROP 数据库失败" -ForegroundColor Red
    exit $LASTEXITCODE
}

foreach ($file in $files) {
    $path = Join-Path $root $file
    if (-not (Test-Path $path)) {
        Write-Host "跳过不存在的文件：$file" -ForegroundColor DarkGray
        continue
    }
    Write-Host "执行 $file" -ForegroundColor Green
    # 用 Get-Content -Encoding UTF8 读取 + $OutputEncoding=UTF8 管道输出
    # 确保 SQL 文件中的 UTF-8 中文正确传递给 mysql 客户端
    Get-Content $path -Encoding UTF8 | & $mysql -uroot -p$env:DB_PASSWORD --default-character-set=utf8mb4 2>$null
    if ($LASTEXITCODE -ne 0) {
        Write-Host "执行失败：$file" -ForegroundColor Red
        exit $LASTEXITCODE
    }
}

Write-Host "数据库初始化完成" -ForegroundColor Green