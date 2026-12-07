// 对未采用的 44 家做第二轮召回：多关键词变体 + 城市前缀
const fs = require('fs');
const path = require('path');
const ROOT = path.resolve(__dirname, '..'); // 项目根：跟随脚本位置，不依赖绝对路径
const JSONP = ROOT + '/dataset/ctrip-match/ctrip-match.json';
const UA = 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1';

const data = JSON.parse(fs.readFileSync(JSONP, 'utf8'));
const hotels = JSON.parse(fs.readFileSync(ROOT + '/scripts/_hotels_raw.json', 'utf8'));

const NOISE = /[·•\.\-—_|｜/\\()（）\[\]【】{}<>《》"'“”‘’\s,，、:：;；!！?？+&@＆@#￥$%^*=~`]/g;
const BRAND = /酒店|宾馆|旅馆|公寓|客栈|民宿|度假|旅店|旅租|饭店|商务|精品|快捷|连锁|oyo/g;
const core = s => String(s || '').replace(/（[^）]*）|\([^)]*\)/g, '').toLowerCase().replace(NOISE, '').replace(BRAND, '');
function bg(s) { const m = new Map(); for (let i = 0; i < s.length - 1; i++) { const g = s.slice(i, i + 2); m.set(g, (m.get(g) || 0) + 1); } return m; }
function dice(a, b) { if (!a || !b) return 0; if (a === b) return 1; const A = bg(a), B = bg(b); let i = 0, t = 0; for (const [g, c] of A) { t += c; if (B.has(g)) i += Math.min(c, B.get(g)); } for (const [, c] of B) t += c; return t ? 2 * i / t : 0; }
function km(a, b, c, d) { if ([a, b, c, d].some(x => x == null || isNaN(x))) return null; const R = 6371, rad = x => x * Math.PI / 180; const dLat = rad(c - a), dLng = rad(d - b); const h = Math.sin(dLat / 2) ** 2 + Math.cos(rad(a)) * Math.cos(rad(c)) * Math.sin(dLng / 2) ** 2; return 2 * R * Math.asin(Math.sqrt(h)); }

async function suggest(kw) {
  const u = 'https://m.ctrip.com/restapi/h5api/globalsearch/search?action=gsonline&source=globalonline&keyword=' + encodeURIComponent(kw) + '&t=' + Date.now();
  const r = await fetch(u, { headers: { 'User-Agent': UA, 'Accept': 'application/json, */*', 'Referer': 'https://m.ctrip.com/' }, signal: AbortSignal.timeout(15000) });
  if (!r.ok) throw new Error('HTTP ' + r.status);
  const j = await r.json();
  return (j.data || []).filter(x => x && x.type === 'hotel' && x.id);
}

const pending = data.results.filter(r => !r.adopt);
console.log('待二次召回:', pending.length);

(async () => {
  const found = [];
  for (const r of pending) {
    const h = hotels.find(x => x.name === r.name) || { name: r.name, city: r.city };
    const noParen = r.name.replace(/（[^）]*）|\([^)]*\)/g, '');
    const tokens = noParen.split(/[·•\|｜]/).map(s => s.trim()).filter(Boolean);
    const kws = new Set();
    kws.add(r.city + noParen);
    kws.add(noParen + r.city);
    for (const t of tokens) if (t.length >= 2) kws.add(t);
    if (noParen.length > 4) kws.add(noParen.slice(0, 4));
    kws.add(noParen);

    let best = null;
    for (const kw of [...kws].slice(0, 6)) {
      let cs = [];
      try { cs = await suggest(kw); } catch (e) { continue; }
      for (const c of cs) {
        const d = km(h.lat, h.lng, c.lat, c.lon);
        const sc = dice(core(r.name), core(c.word || ''));
        if (!best || (d != null && (best.d == null || d < best.d))) best = { c, d, sc, kw };
      }
      if (best && best.d != null && best.d <= 0.15) break;
    }
    const ok = best && best.d != null && best.d <= 0.5 && best.sc >= 0.3;
    if (ok) {
      found.push({ name: r.name, city: r.city, id: best.c.id, word: best.c.word, distKm: +best.d.toFixed(3), dice: +best.sc.toFixed(2), kw: best.kw });
      console.log('✓', r.name, '(' + r.city + ') =>', best.c.word, best.c.id, (best.d * 1000).toFixed(0) + 'm', 'dice', best.sc.toFixed(2));
    } else if (best) {
      console.log('·', r.name, '(' + r.city + ') 最近候选', best.c.word, best.d == null ? '?' : (best.d * 1000).toFixed(0) + 'm', 'dice', best.sc.toFixed(2));
    }
  }
  fs.writeFileSync(ROOT + '/dataset/ctrip-match/round2.json', JSON.stringify(found, null, 2));
  console.log('\n二轮新命中:', found.length);
})();
