<#
  一键本地部署（队友版）
  ============================================================
  从 Gitee 下载/克隆本项目后，直接运行本脚本即可把项目跑起来：
    双击 "一键本地部署.cmd"
    或：powershell -ExecutionPolicy Bypass -File scripts\deploy-local.ps1

  脚本会自动完成：
    1. 检查 JDK 17+ / Node 18+（缺了会告诉你装哪个）
    2. 生成 scripts\.env.local 与 backend\config\application-local.yml（问一次数据库密码）
    3. 建库并导入 sql\ 下全部脚本（已初始化则跳过，不覆盖数据）
    4. 打包后端 jar（没装 Maven 会自动下载一份到 .tools\）
    5. 启动后端 8080 + 前端 5173，等到服务真正就绪后打开浏览器

  可选参数：
    -Rebuild      强制重新打包后端 jar
    -ResetDb      清空并重建数据库（会丢数据，慎用）
    -SkipBrowser  成功后不自动打开浏览器
    -DryRun       只做环境检查/配置生成/数据库/打包，不启动服务
    -DbPassword   直接传入 MySQL 密码，跳过询问
#>
param(
    [switch]$Rebuild,
    [switch]$ResetDb,
    [switch]$SkipBrowser,
    [switch]$DryRun,
    [string]$DbPassword = ''
)

$ErrorActionPreference = 'Continue'

# 管道给 mysql 客户端时中文必须走 UTF-8，否则 SQL 里的中文会变问号
$OutputEncoding = [System.Text.Encoding]::UTF8
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$root = Split-Path -Parent $PSScriptRoot
$backendDir = Join-Path $root 'backend'
$frontendDir = Join-Path $root 'frontend'
$sqlDir = Join-Path $root 'sql'
$configDir = Join-Path $backendDir 'config'
$envFile = Join-Path $PSScriptRoot '.env.local'
$jar = Join-Path $backendDir 'target\mxyxy-demo-0.1.0.jar'

function Write-Step($n, $text) {
    Write-Host ''
    Write-Host "[$n] $text" -ForegroundColor Cyan
}
function Write-Ok($text)  { Write-Host "      $text" -ForegroundColor Green }
function Write-Note($text) { Write-Host "      $text" -ForegroundColor DarkGray }
function Write-Warn2($text) { Write-Host "      $text" -ForegroundColor Yellow }
function Fail($text, $hint) {
    Write-Host ''
    Write-Host "[失败] $text" -ForegroundColor Red
    if ($hint) { Write-Host "       $hint" -ForegroundColor Gray }
    Write-Host ''
    exit 1
}

# ---------------------------------------------------------------
# 调用 mysql 客户端的三个封装
# 关键点：原生命令往 stderr 写东西时，在 $ErrorActionPreference='Stop' 下
# 会被 PowerShell 当成"终止性错误"，导致明明成功却走进 catch 分支。
# 所以这里临时把 EAP 降为 Continue，只用 $LASTEXITCODE 判断成败。
# （历史坑：mysql 打印 "Using a password on the command line" 警告 →
#   误判"库不存在" → 把种子数据重复灌进已有库）
# ---------------------------------------------------------------
function Invoke-MySqlQuery {
    param($Exe, [string[]]$ArgsList, [string]$Query)
    $prev = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $out = & $Exe @ArgsList -N -B -e $Query 2>$null
        $code = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $prev
    }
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
    } finally {
        $ErrorActionPreference = $prev
    }
    return $code
}

function Invoke-MySqlFile {
    param($Exe, [string[]]$ArgsList, [string]$Path)
    $prev = $ErrorActionPreference
    $prevOut = $OutputEncoding
    $ErrorActionPreference = 'Continue'
    try {
        # 用管道喂给 mysql：避免中文路径在 mysql 客户端里变成乱码
        # 注意：PowerShell 5.1 的 $OutputEncoding 默认是 ASCII，管道里的中文会变成 '?' 写进库
        # （曾导致 17_more_hotels.sql 导入后城市名全为 '??'）；必须临时切到 UTF-8
        $OutputEncoding = [System.Text.Encoding]::UTF8
        $sqlText = Get-Content -LiteralPath $Path -Encoding UTF8 -Raw
        $sqlText | & $Exe @ArgsList --default-character-set=utf8mb4
        $code = $LASTEXITCODE
    } finally {
        $OutputEncoding = $prevOut
        $ErrorActionPreference = $prev
    }
    return $code
}

# 脱离会话启动进程（用 .NET 而不是 Start-Process：
# 某些带 bash 环境变量的终端里，Start-Process 会因 Path/PATH 重复键直接报错）
function Start-Detached {
    param([string]$FilePath, [string[]]$ArgumentList, [string]$WorkingDir)
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $FilePath
    $psi.Arguments = (($ArgumentList | ForEach-Object { if ($_ -match '\s') { '"' + $_ + '"' } else { $_ } }) -join ' ')
    $psi.WorkingDirectory = $WorkingDir
    $psi.UseShellExecute = $true
    $psi.WindowStyle = [System.Diagnostics.ProcessWindowStyle]::Hidden
    [System.Diagnostics.Process]::Start($psi) | Out-Null
}

function Test-PortListen($port) {
    try {
        $c = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction Stop
        return ($null -ne $c)
    } catch {
        return $false
    }
}

function Test-UrlOk($url) {
    try {
        $r = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 3
        return ($r.StatusCode -eq 200)
    } catch {
        return $false
    }
}

# 解析 "java -version" 的主版本号（1.8 / 17 / 21 都能认）
function Get-JavaMajor {
    if (-not (Get-Command java -ErrorAction SilentlyContinue)) { return 0 }
    $out = & java -version 2>&1 | Out-String
    if ($out -match 'version "(\d+)\.(\d+)') {
        $major = [int]$Matches[1]
        if ($major -eq 1) { return [int]$Matches[2] }
        return $major
    }
    if ($out -match 'version "(\d+)') { return [int]$Matches[1] }
    return 0
}

function Get-NodeMajor {
    if (-not (Get-Command node -ErrorAction SilentlyContinue)) { return 0 }
    $v = (& node -v 2>&1) -replace '^v', ''
    return [int]($v.Split('.')[0])
}

# 在常见安装位置找 mysql.exe（PATH 里没有也能用）
function Find-MySql {
    $cmd = Get-Command mysql -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }

    $candidates = @()
    foreach ($base in @('C:\Program Files\MySQL', 'C:\Program Files (x86)\MySQL', 'C:\xampp\mysql', 'C:\wamp64\bin\mysql', 'C:\laragon\bin\mysql')) {
        if (Test-Path $base) {
            $candidates += Get-ChildItem -Path $base -Recurse -Filter 'mysql.exe' -ErrorAction SilentlyContinue |
                Where-Object { $_.FullName -match '\\bin\\mysql\.exe$' }
        }
    }
    if ($candidates.Count -gt 0) {
        return ($candidates | Sort-Object FullName -Descending | Select-Object -First 1).FullName
    }
    return $null
}

# 3306 未监听时，尝试自动启动同目录下的 mysqld（解压版 MySQL 常用形态）
function Ensure-MySqlRunning {
    param([string]$MySqlExe, [string]$Port = '3306')

    if (Get-NetTCPConnection -LocalPort ([int]$Port) -State Listen -ErrorAction SilentlyContinue) { return $true }

    $mysqld = $null
    if ($MySqlExe) {
        $candidate = Join-Path (Split-Path -Parent $MySqlExe) 'mysqld.exe'
        if (Test-Path $candidate) { $mysqld = $candidate }
    }
    if (-not $mysqld) {
        $cmd = Get-Command mysqld -ErrorAction SilentlyContinue
        if ($cmd) { $mysqld = $cmd.Source }
    }
    if (-not $mysqld) { return $false }

    $homeDir = Split-Path -Parent (Split-Path -Parent $mysqld)
    $ini = Join-Path $homeDir 'my.ini'

    # Windows 下 InnoDB native AIO 会触发断言崩溃（os0file.cc:3776），
    # 通过命令行参数关闭即可，不修改用户的 my.ini（避免误写进 [client] 段）
    Write-Warn2 "MySQL 未启动，正在自动启动：$mysqld"
    $startArgs = @('--innodb-use-native-aio=0')
    if (Test-Path $ini) { $startArgs = @("--defaults-file=$ini") + $startArgs }
    Start-Process -FilePath $mysqld -ArgumentList $startArgs -WorkingDirectory $homeDir -WindowStyle Hidden
    for ($i = 0; $i -lt 60; $i++) {
        Start-Sleep -Milliseconds 500
        if (Get-NetTCPConnection -LocalPort ([int]$Port) -State Listen -ErrorAction SilentlyContinue) {
            Write-Ok "MySQL 已启动并监听 $Port"
            return $true
        }
    }
    return $false
}

# 找可用的 Maven：PATH → MAVEN_HOME → .tools → IDEA 内置
function Find-Maven {
    $cmd = Get-Command mvn -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }

    $tries = @()
    if ($env:MAVEN_HOME) { $tries += (Join-Path $env:MAVEN_HOME 'bin\mvn.cmd') }
    $tries += (Join-Path $root '.tools\maven\bin\mvn.cmd')

    $ideaRoot = 'C:\Program Files\JetBrains'
    if (Test-Path $ideaRoot) {
        foreach ($d in (Get-ChildItem -Path $ideaRoot -Directory -ErrorAction SilentlyContinue)) {
            $tries += (Join-Path $d.FullName 'plugins\maven\lib\maven3\bin\mvn.cmd')
        }
    }
    foreach ($t in $tries) {
        if ($t -and (Test-Path $t)) { return $t }
    }
    return $null
}

# 自动下载一份 Maven 到 .tools\maven（只需一次，约 9 MB）
function Install-Maven {
    $dest = Join-Path $root '.tools\maven'
    $zip = Join-Path $root '.tools\maven.zip'
    New-Item -ItemType Directory -Path (Join-Path $root '.tools') -Force | Out-Null
    if (Test-Path $zip) { Remove-Item $zip -Force }

    $urls = @(
        'https://mirrors.tuna.tsinghua.edu.cn/apache/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.zip',
        'https://mirrors.aliyun.com/apache/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.zip',
        'https://archive.apache.org/dist/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.zip'
    )
    $done = $false
    foreach ($u in $urls) {
        try {
            Write-Note "下载 $u"
            Invoke-WebRequest -Uri $u -OutFile $zip -UseBasicParsing -TimeoutSec 120
            if ((Get-Item $zip).Length -gt 1MB) { $done = $true; break }
        } catch {
            Write-Note "该地址不可用，换下一个"
        }
    }
    if (-not $done) { Fail 'Maven 自动下载失败（三个镜像都不通）' '请手动安装 Maven 后重试，或把 Maven 解压到 .tools\maven' }

    $tmp = Join-Path $root '.tools\_mvn_tmp'
    if (Test-Path $tmp) { Remove-Item $tmp -Recurse -Force }
    Expand-Archive -Path $zip -DestinationPath $tmp -Force
    $inner = Get-ChildItem -Path $tmp -Directory | Select-Object -First 1
    if (-not $inner) { Fail 'Maven 压缩包解压异常' '删除 .tools 目录后重试' }
    if (Test-Path $dest) { Remove-Item $dest -Recurse -Force }
    Move-Item -Path $inner.FullName -Destination $dest
    Remove-Item $tmp -Recurse -Force -ErrorAction SilentlyContinue
    Remove-Item $zip -Force -ErrorAction SilentlyContinue
    Write-Ok "Maven 已就绪：$dest"
    return (Join-Path $dest 'bin\mvn.cmd')
}

Write-Host ''
Write-Host '============================================' -ForegroundColor Cyan
Write-Host '   觅行云小游 · 一键本地部署' -ForegroundColor Cyan
Write-Host '============================================' -ForegroundColor Cyan
Write-Host "   项目目录：$root"

# ---------------------------------------------------------------
# [1/6] 环境检查
# ---------------------------------------------------------------
Write-Step '1/6' '检查运行环境'

$javaMajor = Get-JavaMajor
if ($javaMajor -eq 0) {
    Fail '未找到 Java（java 不在 PATH 里）' '请安装 JDK 17 或更高版本：https://adoptium.net/zh-CN/temurin/releases/?version=17'
}
if ($javaMajor -lt 17) {
    Fail "Java 版本过低：$javaMajor，需要 17 以上" '请安装 JDK 17+：https://adoptium.net/zh-CN/temurin/releases/?version=17'
}
Write-Ok "Java $javaMajor"

$nodeMajor = Get-NodeMajor
if ($nodeMajor -eq 0) {
    Fail '未找到 Node.js（node 不在 PATH 里）' '请安装 Node 18+（推荐 20 LTS）：https://nodejs.org/zh-cn/download'
}
if ($nodeMajor -lt 18) {
    Fail "Node 版本过低：$nodeMajor，需要 18 以上" '请安装 Node 20 LTS：https://nodejs.org/zh-cn/download'
}
Write-Ok "Node $nodeMajor"
Write-Ok "npm  $((& npm -v 2>&1))"

# ---------------------------------------------------------------
# [2/6] 生成配置
# ---------------------------------------------------------------
Write-Step '2/6' '生成配置文件'

if (-not (Test-Path $envFile)) {
    $example = Join-Path $PSScriptRoot '.env.local.example'
    Copy-Item $example $envFile
    Write-Ok '已由 .env.local.example 生成 scripts\.env.local'
} else {
    Write-Ok 'scripts\.env.local 已存在'
}

# 载入环境变量
$envMap = @{}
foreach ($line in (Get-Content $envFile -Encoding UTF8)) {
    if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
        $k = $Matches[1]
        $v = $Matches[2].Trim().Trim('"').Trim("'")
        if ($v) { $envMap[$k] = $v; Set-Item -Path "env:$k" -Value $v }
    }
}
# .env.cloud.local（OBS / MaaS，可选）
$cloudEnv = Join-Path $PSScriptRoot '.env.cloud.local'
if (Test-Path $cloudEnv) {
    foreach ($line in (Get-Content $cloudEnv -Encoding UTF8)) {
        if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
            $k = $Matches[1]
            $v = $Matches[2].Trim().Trim('"').Trim("'")
            if ($v) { $envMap[$k] = $v; Set-Item -Path "env:$k" -Value $v }
        }
    }
}

# 数据库密码：参数 → 环境变量 → .env.local → 询问
$dbPass = $DbPassword
if (-not $dbPass -and $envMap.ContainsKey('DB_PASSWORD')) { $dbPass = $envMap['DB_PASSWORD'] }
if (-not $dbPass -and $env:DB_PASSWORD) { $dbPass = $env:DB_PASSWORD }
if (-not $dbPass -or $dbPass -eq 'your_mysql_password') {
    Write-Host ''
    Write-Host '      需要本机 MySQL 的 root 密码（只保存在本机 scripts\.env.local，不会提交）' -ForegroundColor Yellow
    $sec = Read-Host '      请输入 MySQL root 密码' -AsSecureString
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
    try { $dbPass = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
    if (-not $dbPass) { Fail '数据库密码为空' '可重跑并加 -DbPassword 你的密码，或手工编辑 scripts\.env.local' }
}

# 把密码回写到 .env.local（占位值或与当前不同就更新），下次不用再问
$curPass = ''
if ($envMap.ContainsKey('DB_PASSWORD')) { $curPass = $envMap['DB_PASSWORD'] }
if ($curPass -ne $dbPass) {
    $content = @(Get-Content $envFile -Encoding UTF8)
    $wrote = $false
    for ($i = 0; $i -lt $content.Count; $i++) {
        if ($content[$i] -match '^\s*DB_PASSWORD\s*=') { $content[$i] = "DB_PASSWORD=$dbPass"; $wrote = $true }
    }
    if (-not $wrote) { $content += "DB_PASSWORD=$dbPass" }
    Set-Content -Path $envFile -Value $content -Encoding UTF8
}
$env:DB_PASSWORD = $dbPass
$dbHost = 'localhost'
$dbPort = '3306'
if ($envMap.ContainsKey('DB_HOST') -and $envMap['DB_HOST']) { $dbHost = $envMap['DB_HOST'] }
if ($envMap.ContainsKey('DB_PORT') -and $envMap['DB_PORT']) { $dbPort = $envMap['DB_PORT'] }
if ($dbHost -eq 'localhost') { $dbHost = '127.0.0.1' }
$env:DB_HOST = $dbHost
$env:DB_PORT = $dbPort
$dbUser = 'root'
if ($envMap.ContainsKey('DB_USERNAME') -and $envMap['DB_USERNAME']) { $dbUser = $envMap['DB_USERNAME'] }

# 后端外部配置：放在 backend\config\，启动时用 --spring.config.additional-location 指过去
# 好处：jar 打包后改配置仍然生效，不用重新打包
New-Item -ItemType Directory -Path $configDir -Force | Out-Null
$localCfg = Join-Path $configDir 'application-local.yml'
$cfgTpl = Join-Path $backendDir 'src\main\resources\application-local.yml.example'
if (-not (Test-Path $localCfg)) {
    Copy-Item $cfgTpl $localCfg
    Write-Ok '已生成 backend\config\application-local.yml'
} else {
    Write-Ok 'backend\config\application-local.yml 已存在'
}

# 有 OBS 凭据才启用 obs profile
$profiles = 'local'
if ($env:OBS_AK) { $profiles = 'local,obs'; Write-Ok '检测到 OBS 配置，启用 obs profile' }

if ($env:LLM_API_KEY) { Write-Ok '检测到 LLM Key，AI 对话可用' }
else { Write-Warn2 '未配置 LLM_API_KEY：AI 对话会返回中文降级提示，其余功能正常' }

# 会话可能注入 PORT/SERVER__PORT，Spring 会误当服务端口
Remove-Item Env:SERVER__PORT -ErrorAction SilentlyContinue
Remove-Item Env:PORT -ErrorAction SilentlyContinue

# ---------------------------------------------------------------
# [3/6] 数据库
# ---------------------------------------------------------------
Write-Step '3/6' '准备数据库'

$mysql = Find-MySql
if (-not $mysql) {
    Write-Warn2 '未找到 mysql 客户端，跳过数据库自动初始化'
    Write-Note '请确认已装 MySQL 8，并把 ...\MySQL Server 8.0\bin 加入 PATH 后重跑；'
    Write-Note '或手工执行 sql\ 下脚本（首次需要 01~15 全部）'
} else {
    Write-Ok "mysql 客户端：$mysql"
    if (-not (Ensure-MySqlRunning -MySqlExe $mysql -Port $dbPort)) {
        Fail 'MySQL 3306 未运行，自动启动失败' "请先双击 MySQL 安装目录下的 start-mysql.cmd 启动，再重跑本脚本"
    }
    $mysqlArgs = @('-h', $dbHost, '-P', $dbPort, '-u', $dbUser, "-p$dbPass")

    # 判断"库是否存在"而不是"表里有没有列"：库存在就绝不重复导入，
    # 避免把种子数据二次灌进已有库（03 号脚本不是幂等的）
    $schemaQuery = "SELECT SCHEMA_NAME FROM information_schema.SCHEMATA WHERE SCHEMA_NAME IN ('wenlv_tourism','wenlv_user_info');"
    $probe = Invoke-MySqlQuery -Exe $mysql -ArgsList $mysqlArgs -Query $schemaQuery
    $hasSchema = ($probe.code -eq 0 -and $probe.out -match 'wenlv_tourism')

    if ($ResetDb) {
        Write-Warn2 '-ResetDb：即将清空 wenlv_tourism / wenlv_user_info'
        $null = Invoke-MySqlExec -Exe $mysql -ArgsList $mysqlArgs -Query 'DROP DATABASE IF EXISTS `wenlv_tourism`; DROP DATABASE IF EXISTS `wenlv_user_info`;'
        $hasSchema = $false
    }

    $hotels = '0'
    if ($hasSchema) {
        $hotelsProbe = Invoke-MySqlQuery -Exe $mysql -ArgsList $mysqlArgs -Query 'SELECT COUNT(*) FROM wenlv_tourism.hotel;'
        if ($hotelsProbe.code -eq 0) { $hotels = $hotelsProbe.out }
    }

    if ($hasSchema -and $hotels -ne '0') {
        Write-Ok "数据库已存在（酒店 $hotels 家），跳过导入"
        Write-Note '需要重建请加参数 -ResetDb（会清空数据）'
        # 幂等增量脚本：已有库不会走全量导入，但新增表需要用 CREATE TABLE IF NOT EXISTS 补上
        # 17/18/19 号为幂等酒店补充（WHERE NOT EXISTS）：07_real_hotels.sql 含 TRUNCATE 重建
        # 17 城基础数据，重建后必须补跑 17-19 号恢复其余城市（含前端下拉全部城市）
        $incrementalScripts = @('16_trip_reminder.sql', '17_more_hotels.sql', '18_more_hotels.sql', '19_more_hotels.sql')
        foreach ($name in $incrementalScripts) {
            $incFile = Join-Path $sqlDir $name
            if (-not (Test-Path $incFile)) { continue }
            $code = Invoke-MySqlFile -Exe $mysql -ArgsList $mysqlArgs -Path $incFile
            if ($code -eq 0) { Write-Ok "已执行增量脚本：$name" }
            else { Write-Warn2 "增量脚本执行失败：$name（可手工执行）" }
        }
    } elseif ($hasSchema -and $hotels -eq '0') {
        Write-Warn2 '检测到空库（表在但没数据），为安全起见不自动灌数据'
        Write-Note '请加参数 -ResetDb 重建：scripts\deploy-local.ps1 -ResetDb'
    } else {
        $files = Get-ChildItem -Path $sqlDir -Filter '*.sql' | Sort-Object Name
        Write-Ok "开始导入 $($files.Count) 个 SQL 脚本（首次约 1~2 分钟）"
        foreach ($f in $files) {
            Write-Host "      -> $($f.Name)" -ForegroundColor DarkGray
            $code = Invoke-MySqlFile -Exe $mysql -ArgsList $mysqlArgs -Path $f.FullName
            if ($code -ne 0) {
                Fail "导入失败：$($f.Name)" "可手工执行：& '$mysql' -u$dbUser -p --default-character-set=utf8mb4 < $($f.FullName)"
            }
        }
        $hotelsAfter = Invoke-MySqlQuery -Exe $mysql -ArgsList $mysqlArgs -Query 'SELECT COUNT(*) FROM wenlv_tourism.hotel;'
        $attrAfter = Invoke-MySqlQuery -Exe $mysql -ArgsList $mysqlArgs -Query 'SELECT COUNT(*) FROM wenlv_tourism.attraction;'
        Write-Ok "导入完成：酒店 $($hotelsAfter.out) 家、景区 $($attrAfter.out) 条"
    }
}

# ---------------------------------------------------------------
# [4/6] 打包后端
# ---------------------------------------------------------------
Write-Step '4/6' '准备后端 jar'

if ((Test-Path $jar) -and (-not $Rebuild)) {
    Write-Ok "jar 已存在（$([math]::Round((Get-Item $jar).Length/1MB,1)) MB），跳过打包"
    Write-Note '改过后端代码请加参数 -Rebuild 重新打包'
} else {
    # jar 被运行中的 java 占用时打包会失败，先停掉
    $holder = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue |
              Select-Object -First 1 -ExpandProperty OwningProcess
    if ($holder) {
        Write-Note "停止占用 8080 的进程（PID $holder）"
        taskkill /PID $holder /F 2>$null | Out-Null
        Start-Sleep -Seconds 3
    }

    $mvnCmd = Find-Maven
    if (-not $mvnCmd) {
        Write-Note '未检测到 Maven，自动下载一份到 .tools\maven'
        $mvnCmd = Install-Maven
    } else {
        Write-Ok "使用 Maven：$mvnCmd"
    }

    Write-Ok '开始打包（首次需要联网下载依赖，1~3 分钟）'
    Push-Location $backendDir
    try {
        $mvnArgs = @('-B', '-s', 'maven-settings.xml', '-DskipTests', 'package')
        if ($env:MAVEN_OFFLINE -eq '1') { $mvnArgs = @('-o') + $mvnArgs }
        & $mvnCmd @mvnArgs
        $code = $LASTEXITCODE
    } finally {
        Pop-Location
    }
    if ($code -ne 0 -or -not (Test-Path $jar)) {
        Fail "后端打包失败（Maven 退出码 $code）" '常见原因：网络无法访问 maven.aliyun.com；确认 jar 是否被别的进程占用后重试'
    }
    Write-Ok "打包完成：$([math]::Round((Get-Item $jar).Length/1MB,1)) MB"
}

# ---------------------------------------------------------------
# [5/6] 启动后端
# ---------------------------------------------------------------
Write-Step '5/6' '启动后端（8080）'

if ($DryRun) {
    Write-Ok 'DRYRUN：跳过启动'
} elseif (Test-PortListen 8080) {
    Write-Ok '8080 已在监听，跳过启动'
} else {
    New-Item -ItemType Directory -Path (Join-Path $backendDir 'logs') -Force | Out-Null
    # 交给 node 脚本用 explorer.exe 拉起：脱离本窗口的进程树，
    # 关掉部署窗口后后端继续跑；项目路径含中文也不会被 cmd 的 GBK 打乱
    Write-Ok '启动中（脱离会话，关掉本窗口也不会停）…'
    Push-Location $root
    try {
        & node 'scripts\start-backend-detached.mjs' $profiles
        $startCode = $LASTEXITCODE
    } finally {
        Pop-Location
    }
    if ($startCode -ne 0) {
        Fail '后端启动失败（120 秒内 8080 未监听）' "查看日志：$backendDir\logs\mxyxy-demo.log"
    }
}

# ---------------------------------------------------------------
# [6/6] 前端依赖 + 启动
# ---------------------------------------------------------------
Write-Step '6/6' '启动前端（5173）'

$viteEntry = Join-Path $frontendDir 'node_modules\vite\bin\vite.js'
if (-not (Test-Path $viteEntry)) {
    Write-Ok '安装前端依赖（首次 2~5 分钟）'
    Push-Location $frontendDir
    try {
        & npm install --registry=https://registry.npmmirror.com --no-audit --no-fund
        $npmCode = $LASTEXITCODE
    } finally {
        Pop-Location
    }
    if ($npmCode -ne 0 -or -not (Test-Path $viteEntry)) {
        Fail '前端依赖安装失败' '可手动执行：cd frontend && npm install --registry=https://registry.npmmirror.com'
    }
} else {
    Write-Ok '前端依赖已就绪'
}

if ($DryRun) {
    Write-Ok 'DRYRUN：跳过启动'
    Write-Host ''
    Write-Host '试运行完成：环境检查 / 配置生成 / 数据库 / 后端打包 / 前端依赖 均已通过' -ForegroundColor Green
    Write-Host ''
    exit 0
}

if (Test-PortListen 5173) {
    Write-Ok '5173 已在监听，跳过启动'
} else {
    Push-Location $root
    try {
        & node 'scripts\start-frontend-detached.mjs' 5173
        $feCode = $LASTEXITCODE
    } finally {
        Pop-Location
    }
    if ($feCode -ne 0) {
        Fail '前端启动失败（90 秒内 5173 未监听）' '可手动排查：cd frontend && npm run dev'
    }
}

# ---------------------------------------------------------------
# 等待并验收
# ---------------------------------------------------------------
Write-Host ''
Write-Host '      等待服务就绪（最多 2 分钟）…' -ForegroundColor DarkGray

$be = $false
$fe = $false
for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Seconds 2
    if (-not $be) { $be = Test-UrlOk 'http://localhost:8080/api/v1/health' }
    if (-not $fe) { $fe = Test-UrlOk 'http://localhost:5173/' }
    if ($be -and $fe) { break }
    if ($i % 5 -eq 4) { Write-Host "      等待中… 后端:$be 前端:$fe" -ForegroundColor DarkGray }
}

if (-not ($be -and $fe)) {
    Write-Host ''
    if (-not $be) {
        Write-Host '[失败] 后端没有起来（8080 无响应）' -ForegroundColor Red
        $errFile = Join-Path $backendDir 'logs\mxyxy-demo.log'
        if (Test-Path $errFile) {
            Write-Host '       后端日志最后 20 行：' -ForegroundColor Gray
            Get-Content $errFile -Tail 20 -Encoding UTF8 | ForEach-Object { Write-Host "       $_" -ForegroundColor DarkGray }
        } else {
            Write-Host "       没有生成日志，手动看真实报错：cd backend; java -jar target\mxyxy-demo-0.1.0.jar --spring.profiles.active=local" -ForegroundColor Gray
        }
        Write-Host '       常见原因：数据库密码不对 / MySQL 没启动 / 8080 被占用' -ForegroundColor Gray
    }
    if (-not $fe) {
        Write-Host '[失败] 前端没有起来（5173 无响应）' -ForegroundColor Red
        Write-Host '       建议手动：cd frontend && npm run dev 看报错' -ForegroundColor Gray
    }
    Write-Host ''
    exit 1
}

# 后端健康且有数据库连接才算真就绪
$health = (Invoke-WebRequest -Uri 'http://localhost:8080/api/v1/health' -UseBasicParsing).Content
Write-Host ''
Write-Host '============================================' -ForegroundColor Green
Write-Host '   部署成功' -ForegroundColor Green
Write-Host '============================================' -ForegroundColor Green
Write-Host "   前端页面：http://localhost:5173/" -ForegroundColor White
Write-Host "   后端接口：http://localhost:8080" -ForegroundColor White
Write-Host "   接口文档：http://localhost:8080/doc.html" -ForegroundColor White
Write-Host "   默认账号：admin / 123456" -ForegroundColor White
Write-Host "   健康状态：$health" -ForegroundColor DarkGray
Write-Host '============================================' -ForegroundColor Green
Write-Host ''
Write-Host '   停止服务：关掉对应的 java / node 进程，或运行 scripts\stop-local.cmd' -ForegroundColor DarkGray
Write-Host ''

if (-not $SkipBrowser) { Start-Detached -FilePath 'explorer.exe' -ArgumentList @('http://localhost:5173/') -WorkingDir $root }
