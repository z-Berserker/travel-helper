<#
  初始化数据库（可单独使用）

  默认行为：库已存在且有数据 → 跳过，绝不重复灌数据
  强制重建：加 -Reset（会 DROP 掉 wenlv_tourism / wenlv_user_info）

  用法：
    powershell -ExecutionPolicy Bypass -File scripts\init-db.ps1
    powershell -ExecutionPolicy Bypass -File scripts\init-db.ps1 -Reset
    powershell -ExecutionPolicy Bypass -File scripts\init-db.ps1 -DbPassword 123456
#>
param(
    [switch]$Reset,
    [string]$DbPassword = ''
)

$ErrorActionPreference = 'Continue'

# PowerShell 5.x 管道默认用 ANSI 编码，中文 SQL 会变问号，必须设成 UTF-8
$OutputEncoding = [System.Text.Encoding]::UTF8
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$root = Split-Path -Parent $PSScriptRoot
$sqlDir = Join-Path $root 'sql'
$envFile = Join-Path $PSScriptRoot '.env.local'

# ---------------------------------------------------------------
# mysql 客户端封装：原生命令写 stderr 时，EAP=Stop 会误抛异常，
# 因此临时降为 Continue，只用 $LASTEXITCODE 判断
# ---------------------------------------------------------------
function Invoke-MySqlQuery {
    param($Exe, [string[]]$ArgsList, [string]$Query)
    $prev = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $out = & $Exe @ArgsList -N -B -e $Query 2>$null
        $code = $LASTEXITCODE
    } finally { $ErrorActionPreference = $prev }
    $text = ''
    if ($null -ne $out) { $text = ($out | Out-String).Trim() }
    return @{ code = $code; out = $text }
}

function Invoke-MySqlExec {
    param($Exe, [string[]]$ArgsList, [string]$Query)
    $prev = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        & $Exe @ArgsList -e $Query 2>$null
        $code = $LASTEXITCODE
    } finally { $ErrorActionPreference = $prev }
    return $code
}

function Invoke-MySqlFile {
    param($Exe, [string[]]$ArgsList, [string]$Path)
    $prev = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $sqlText = Get-Content -LiteralPath $Path -Encoding UTF8 -Raw
        $sqlText | & $Exe @ArgsList --default-character-set=utf8mb4
        $code = $LASTEXITCODE
    } finally { $ErrorActionPreference = $prev }
    return $code
}

# 找 mysql 客户端
function Find-MySql {
    $cmd = Get-Command mysql -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    foreach ($base in @('C:\Program Files\MySQL', 'C:\Program Files (x86)\MySQL', 'C:\xampp\mysql', 'C:\wamp64\bin\mysql', 'C:\laragon\bin\mysql')) {
        if (Test-Path $base) {
            $hit = Get-ChildItem -Path $base -Recurse -Filter 'mysql.exe' -ErrorAction SilentlyContinue |
                   Where-Object { $_.FullName -match '\\bin\\mysql\.exe$' } |
                   Sort-Object FullName -Descending | Select-Object -First 1
            if ($hit) { return $hit.FullName }
        }
    }
    return $null
}

# 载入 .env.local
$envMap = @{}
if (Test-Path $envFile) {
    foreach ($line in (Get-Content $envFile -Encoding UTF8)) {
        if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
            $v = $Matches[2].Trim().Trim('"').Trim("'")
            if ($v) { $envMap[$Matches[1]] = $v }
        }
    }
}

$dbPass = $DbPassword
if (-not $dbPass -and $envMap.ContainsKey('DB_PASSWORD')) { $dbPass = $envMap['DB_PASSWORD'] }
if (-not $dbPass -and $env:DB_PASSWORD) { $dbPass = $env:DB_PASSWORD }
if (-not $dbPass -or $dbPass -eq 'your_mysql_password') {
    $sec = Read-Host '请输入 MySQL root 密码' -AsSecureString
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
    try { $dbPass = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
}
if (-not $dbPass) { Write-Host '数据库密码为空，退出' -ForegroundColor Red; exit 1 }

$dbHost = 'localhost'
if ($envMap.ContainsKey('DB_HOST') -and $envMap['DB_HOST']) { $dbHost = $envMap['DB_HOST'] }
if ($dbHost -eq 'localhost') { $dbHost = '127.0.0.1' }
$dbPort = '3306'
if ($envMap.ContainsKey('DB_PORT') -and $envMap['DB_PORT']) { $dbPort = $envMap['DB_PORT'] }
$dbUser = 'root'
if ($envMap.ContainsKey('DB_USERNAME') -and $envMap['DB_USERNAME']) { $dbUser = $envMap['DB_USERNAME'] }

$mysql = Find-MySql
if (-not $mysql) {
    Write-Host '未找到 mysql.exe，请把 MySQL 的 bin 目录加入 PATH 后重试' -ForegroundColor Red
    Write-Host '常见位置：C:\Program Files\MySQL\MySQL Server 8.0\bin' -ForegroundColor Gray
    exit 1
}
Write-Host "mysql 客户端：$mysql" -ForegroundColor DarkGray

$args = @('-h', $dbHost, '-P', $dbPort, '-u', $dbUser, "-p$dbPass")

# 以"库是否存在"判断，不用"表里有没有列"——后者在库存在时会误判
$schemaProbe = Invoke-MySqlQuery -Exe $mysql -ArgsList $args -Query "SELECT SCHEMA_NAME FROM information_schema.SCHEMATA WHERE SCHEMA_NAME='wenlv_tourism';"
$hasSchema = ($schemaProbe.code -eq 0 -and $schemaProbe.out -match 'wenlv_tourism')

$hotels = '0'
if ($hasSchema) {
    $hp = Invoke-MySqlQuery -Exe $mysql -ArgsList $args -Query 'SELECT COUNT(*) FROM wenlv_tourism.hotel;'
    if ($hp.code -eq 0) { $hotels = $hp.out }
}

if ($hasSchema -and $hotels -ne '0' -and -not $Reset) {
    Write-Host "数据库已初始化（酒店 $hotels 家），跳过。需要重建请加 -Reset" -ForegroundColor Green
    exit 0
}
if ($hasSchema -and $hotels -eq '0' -and -not $Reset) {
    Write-Host '检测到空库（表在但无数据），为避免重复灌数据已停止。' -ForegroundColor Yellow
    Write-Host '请加 -Reset 重建：scripts\init-db.ps1 -Reset' -ForegroundColor Yellow
    exit 1
}

if ($Reset) {
    Write-Host 'DROP 旧数据库…' -ForegroundColor Yellow
    $null = Invoke-MySqlExec -Exe $mysql -ArgsList $args -Query 'DROP DATABASE IF EXISTS `wenlv_tourism`; DROP DATABASE IF EXISTS `wenlv_user_info`;'
}

# 按文件名顺序执行 sql/ 下全部脚本（01 → 15，含携程直达数据）
$files = Get-ChildItem -Path $sqlDir -Filter '*.sql' | Sort-Object Name
Write-Host "开始导入 $($files.Count) 个脚本…" -ForegroundColor Cyan
foreach ($f in $files) {
    Write-Host "  -> $($f.Name)" -ForegroundColor DarkGray
    $code = Invoke-MySqlFile -Exe $mysql -ArgsList $args -Path $f.FullName
    if ($code -ne 0) {
        Write-Host "执行失败：$($f.Name)" -ForegroundColor Red
        exit $code
    }
}

$hp2 = Invoke-MySqlQuery -Exe $mysql -ArgsList $args -Query 'SELECT COUNT(*) FROM wenlv_tourism.hotel;'
$ap2 = Invoke-MySqlQuery -Exe $mysql -ArgsList $args -Query 'SELECT COUNT(*) FROM wenlv_tourism.attraction;'
Write-Host "数据库初始化完成：酒店 $($hp2.out) 家、景区 $($ap2.out) 条" -ForegroundColor Green
