$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $PSScriptRoot ".env.local"

if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        if ($_ -match '^\s*([^#][^=]*)=(.*)$') {
            $name = $matches[1].Trim()
            $value = $matches[2].Trim()
            [Environment]::SetEnvironmentVariable($name, $value, "Process")
        }
    }
}

if (-not $env:DB_PASSWORD) {
    Write-Host "请先在 scripts/.env.local 中配置 DB_PASSWORD" -ForegroundColor Yellow
    exit 1
}

$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin\java.exe" } else { "java" }
$jar = Join-Path $root "backend\target\mxyxy-demo-0.1.0.jar"

if (-not (Test-Path $jar)) {
    Write-Host "未找到后端 jar，请先在 backend 目录执行构建" -ForegroundColor Yellow
    exit 1
}

Set-Location (Join-Path $root "backend")
Write-Host "启动后端：http://localhost:8080" -ForegroundColor Green
& $java -jar $jar --spring.profiles.active=local
