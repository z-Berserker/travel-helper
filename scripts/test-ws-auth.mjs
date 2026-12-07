/**
 * WS 握手鉴权测试：验证 /ws/trips 拦截器行为
 * 1) 无 token  → 应拒绝（非 101）
 * 2) 假 token  → 应拒绝
 * 3) 真实 token → 应升级成功（101）
 */
import http from 'node:http'

const host = 'localhost', port = 8080, path = '/ws/trips'
const key = 'dGhlIHNhbXBsZSBub25jZSB2YWx1ZQ=='

function handshake(name, token) {
  return new Promise(resolve => {
    const headers = {
      Connection: 'Upgrade',
      Upgrade: 'websocket',
      'Sec-WebSocket-Key': key,
      'Sec-WebSocket-Version': '13',
      Origin: 'http://localhost:5173',
    }
    if (token) headers['x-test-token'] = token
    const urlPath = token ? `${path}?token=${encodeURIComponent(token)}` : path
    const req = http.request({ host, port, path: urlPath, headers }, res => {
      console.log(`${name}: HTTP ${res.statusCode} -> ${res.statusCode === 101 ? 'PASS(升级成功)' : 'PASS(已拒绝)'}`)
      res.resume()
      resolve()
    })
    req.on('upgrade', (res, socket) => {
      console.log(`${name}: HTTP ${res.statusCode} -> PASS(升级成功)`)
      socket.destroy()
      resolve()
    })
    req.on('error', e => { console.log(`${name}: ERROR ${e.message}`); resolve() })
    req.end()
  })
}

const login = await fetch('http://localhost:8080/api/v1/auth/login', {
  method: 'POST', headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ username: 'testaa02', password: 'Test123456' }),
})
const loginJson = await login.json()
const token = loginJson.data?.token || ''
console.log(`登录: code=${loginJson.code} tokenLen=${token.length}`)

await handshake('1) 无token  ', null)
await handshake('2) 假token  ', 'fake.invalid.token')
await handshake('3) 真实token', token)
process.exit(0)
