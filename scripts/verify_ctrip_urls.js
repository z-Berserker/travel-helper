// 逐条校验携程详情页：拉 title，比对是否真是目标酒店
const fs = require('fs');
const https = require('https');

const path = require('path');
const ROOT = path.resolve(__dirname, '..');
const JSONP = ROOT + '/dataset/ctrip-match/ctrip-match.json';
const UA = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36';
const NOISE = /[·•\.\-—_|｜/\\()（）\[\]【】{}<>《》"'“”‘’\s,，、:：;；!！?？+&＆@#￥$%^*=~`]/g;
const BRAND = /酒店|宾馆|旅馆|公寓|客栈|民宿|度假|旅店|旅租|饭店|商务|精品|快捷|连锁|oyo/g;

function core(s) {
  return String(s || '').replace(/预订.*$/, '').replace(/（[^）]*）|\([^)]*\)/g, '').toLowerCase().replace(NOISE, '').replace(BRAND, '');
}
function bg(s) { const m = new Map(); for (let i = 0; i < s.length - 1; i++) { const g = s.slice(i, i + 2); m.set(g, (m.get(g) || 0) + 1); } return m; }
function dice(a, b) {
  if (!a || !b) return 0; if (a === b) return 1;
  const A = bg(a), Bn = bg(b); let i = 0, t = 0;
  for (const [g, c] of A) { t += c; if (Bn.has(g)) i += Math.min(c, Bn.get(g)); }
  for (const [, c] of Bn) t += c;
  return t ? 2 * i / t : 0;
}
function get(u) {
  return new Promise(res => {
    const r = https.get(u, { headers: { 'User-Agent': UA, 'Accept-Language': 'zh-CN,zh;q=0.9' } }, rs => {
      let b = '';
      rs.on('data', x => { if (b.length < 40000) b += x; });
      rs.on('end', () => res({ s: rs.statusCode, b, loc: rs.headers.location }));
    });
    r.on('error', e => res({ s: 0, err: e.message }));
    r.setTimeout(15000, () => { r.destroy(); res({ s: 0, err: 'timeout' }); });
  });
}

(async () => {
  const data = JSON.parse(fs.readFileSync(JSONP, 'utf8'));
  const targets = data.results.filter(r => r.adopt && !r.verify);
  console.log('待校验:', targets.length);

  let done = 0, pass = 0, fail = 0;
  const CONC = 5;

  async function one(r) {
    const u = 'https://hotels.ctrip.com/hotels/' + r.ctripId + '.html';
    const res = await get(u);
    let title = '';
    if (res.s === 200) title = ((res.b.match(/<title>([^<]*)<\/title>/) || [, ''])[1] || '').trim();
    const tcore = core(title);
    const hcore = core(r.name);
    const d = dice(hcore, tcore);
    const ok = res.s === 200 && (tcore.includes(hcore) || hcore.includes(tcore) || d >= 0.6);
    r.verify = { status: res.s, title: title.slice(0, 70), dice: +d.toFixed(2), ok };
    if (ok) pass++; else { fail++; r.adopt = false; r.grade = 'V'; }
    if (++done % 25 === 0) console.log('  ', done + '/' + targets.length, '| 通过', pass, '失败', fail);
  }

  const q = targets.slice();
  await Promise.all(Array.from({ length: CONC }, async () => { while (q.length) await one(q.shift()); }));

  fs.writeFileSync(JSONP, JSON.stringify(data, null, 2));
  const bad = data.results.filter(r => r.grade === 'V');
  console.log('\n=== 校验结果 ===');
  console.log('通过', pass, '| 失败', fail);
  if (bad.length) {
    console.log('--- 未通过明细 ---');
    bad.slice(0, 25).forEach(r => console.log([r.name + '(' + r.city + ')', '=> ' + r.ctripWord, r.ctripId, 'title:' + (r.verify && r.verify.title), 'dice ' + (r.verify && r.verify.dice), 'st ' + (r.verify && r.verify.status)].join(' | ')));
  }
})();
