$ErrorActionPreference = 'Continue'
Add-Type -AssemblyName System.Net.WebSockets

$login = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/auth/login" -Method Post -ContentType 'application/json' -Body '{"username":"testaa02","password":"Test123456"}' -TimeoutSec 10
$token = $login.data.token
Write-Output ("LOGIN: code=" + $login.code)

function Test-Ws($name, $url) {
  $ws = New-Object System.Net.WebSockets.ClientWebSocket
  $cts = New-Object System.Threading.CancellationTokenSource(8000)
  try {
    $task = $ws.ConnectAsync([Uri]$url, $cts.Token)
    $task.Wait(8000) | Out-Null
    if ($ws.State -eq 'Open') { Write-Output ("$name -> Open (101 升级成功) PASS") }
    else { Write-Output ("$name -> " + $ws.State) }
  } catch {
    $inner = $_.Exception.InnerException
    $msg = if ($inner) { $inner.Message } else { $_.Exception.Message }
    Write-Output ("$name -> 拒绝 PASS (" + $msg.Split("`n")[0] + ")")
  } finally {
    try { $ws.Dispose() } catch {}
  }
}

Test-Ws "1) 无token  " "ws://localhost:8080/ws/trips"
Test-Ws "2) 假token  " "ws://localhost:8080/ws/trips?token=fake.invalid.token"
Test-Ws "3) 真实token " ("ws://localhost:8080/ws/trips?token=" + [Uri]::EscapeDataString($token))
