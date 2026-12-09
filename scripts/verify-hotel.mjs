/** 验证酒店 recommend 各传参形态 */
const login = await fetch('http://localhost:8080/api/v1/auth/login', {
  method: 'POST', headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ username: 'testaa02', password: 'Test123456' }),
})
const token = (await login.json()).data.token

async function call(label, qs) {
  const r = await (await fetch('http://localhost:8080/api/v1/hotels/recommend' + qs, {
    headers: { Authorization: 'Bearer ' + token },
  })).json()
  const list = (r.data || []).slice(0, 3).map(h => `${h.name}|city=${h.city}`)
  const lines = [`${label} -> code=${r.code} count=${(r.data || []).length}`, ...list]
  return lines
}

const fs = await import('node:fs')
const out = []
out.push(...await call('cities=北京        ', '?cities=' + encodeURIComponent('北京')))
out.push(...await call('cities=唐山,承德  ', '?cities=' + encodeURIComponent('唐山,承德')))
out.push(...await call('city=北京         ', '?city=' + encodeURIComponent('北京')))
out.push(...await call('city=唐山市       ', '?city=' + encodeURIComponent('唐山市')))
out.push(...await call('无参数            ', ''))
fs.writeFileSync('D:/ict/wenlv-demo/scripts/.hotel-verify.txt', out.join('\n'), 'utf8')
console.log('done')
