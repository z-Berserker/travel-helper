# 云端一键部署脚本（wenlv-demo）
# 目的：固化 AMAP_KEY 注入，防止"云上手改 .env 但 auto_deploy.py 漏带 --env 导致复发"。
# 密钥来源：scripts/.env.local（已被 .gitignore 忽略，不入库），本脚本自身不含明文密钥。
#
# 用法：
#   $env:HW_ACCESS_KEY = "<你的HW_ACCESS_KEY>"   # 运行前手动填入环境变量，勿写进任何文件
#   $env:HW_SECRET_KEY = "<你的HW_SECRET_KEY>"
#   .\deploy-cloud.ps1 -DbPassword "<数据库root密码>"
# 试运行（只打印遮掩后的命令，不实际部署）：
#   .\deploy-cloud.ps1 -DbPassword "<数据库root密码>" -DryRun

param(
    [Parameter(Mandatory = $true)][string]$DbPassword,
    [switch]$DryRun
)

$ErrorActionPreference = "Stop"
$Repo = $PSScriptRoot

function Read-EnvFile([string]$path) {
    $map = @{}
    if (Test-Path $path) {
        Get-Content $path | ForEach-Object {
            if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*?)\s*$') {
                $map[$matches[1]] = $matches[2]
            }
        }
    }
    return $map
}

function Mask([string]$s) {
    if ($s.Length -gt 8) { $s.Substring(0, 8) + "****" } else { "****" }
}

$local = Read-EnvFile (Join-Path $Repo "scripts\.env.local")
$cloud = Read-EnvFile (Join-Path $Repo "scripts\.env.cloud.local")

# 环境变量优先，其次 scripts/.env.local
$AMAP_KEY     = $local["AMAP_KEY"]
$LLM_API_KEY  = $local["LLM_API_KEY"]
if (-not $env:AMAP_KEY -and -not $AMAP_KEY) {
    throw "[中止] AMAP_KEY 未找到：请填入 scripts\.env.local（AMAP_KEY=...）。缺少它会导致云端高德接口失效（历史复发问题）"
}
if (-not $env:AMAP_KEY) { $AMAP_KEY = $local["AMAP_KEY"] } else { $AMAP_KEY = $env:AMAP_KEY }
if (-not $env:LLM_API_KEY) { $LLM_API_KEY = $local["LLM_API_KEY"] } else { $LLM_API_KEY = $env:LLM_API_KEY }
# 云端走 MaaS v2 端点（.env.cloud.local 为准，缺省回退）
$LLM_BASE_URL = $cloud["LLM_BASE_URL"]
if (-not $LLM_BASE_URL) { $LLM_BASE_URL = "https://api.modelarts-maas.com/v2" }

# 关键校验：密钥缺失直接中止（防复发核心逻辑）
if (-not $AMAP_KEY)    { throw "[中止] AMAP_KEY 为空，禁止部署（防复发）" }
if (-not $LLM_API_KEY) { throw "[中止] LLM_API_KEY 为空：请填入 scripts\.env.local（LLM_API_KEY=...）" }
if (-not $DbPassword)  { throw "[中止] DB_PASSWORD 未提供：请通过 -DbPassword 参数传入" }

$deployArgs = @(
    "C:\Users\zs\.codearts\skills\auto-deploy\scripts\auto_deploy.py"
    "--repo", $Repo
    "--app-name", "wenlv-demo"
    "--region", "cn-north-4"
    "--flavor-tier", "performance"
    "--env", "DB_PASSWORD=$DbPassword"
    "--env", "LLM_API_KEY=$LLM_API_KEY"
    "--env", "LLM_BASE_URL=$LLM_BASE_URL"
    "--env", "AMAP_KEY=$AMAP_KEY"
    "--yes"
)

if ($DryRun) {
    Write-Host "[DryRun] 将执行（密钥已遮掩）:"
    Write-Host ("  python {0} --repo {1} --app-name {2} --region {3} --flavor-tier {4}" -f $deployArgs[0], $Repo, "wenlv-demo", "cn-north-4", "performance")
    for ($i = 0; $i -lt $deployArgs.Count; $i++) {
        if ($deployArgs[$i] -eq "--env") {
            $kv = $deployArgs[$i + 1]
            if ($kv -match '^(DB_PASSWORD|LLM_API_KEY|AMAP_KEY)=(.*)$') {
                Write-Host ("  --env {0}={1}" -f $matches[1], (Mask $matches[2]))
            } else {
                Write-Host ("  --env {0}" -f $kv)
            }
        }
    }
    Write-Host "[DryRun] 校验通过：AMAP_KEY 已就绪，不会复发漏注入问题。去掉 -DryRun 即可实际部署。"
    exit 0
}

# 实际部署才需要的校验与凭证
if (-not $env:HW_ACCESS_KEY -or -not $env:HW_SECRET_KEY) {
    throw "[中止] 请先设置 `$env:HW_ACCESS_KEY / `$env:HW_SECRET_KEY（运行前手动填入，勿写进任何文件）"
}

$env:PATH = "C:\Users\zs\.codearts\bin;C:\Users\zs\.workbuddy\binaries\PortableGit\versions\1.2.0\bin;$env:PATH"

Write-Host "[部署] 开始，预计 15~25 分钟..."
python @deployArgs
Write-Host ("[完成] 部署命令已退出，退出码 {0}。请按 REDEPLOY.md 第四节做部署后验证。" -f $LASTEXITCODE)
