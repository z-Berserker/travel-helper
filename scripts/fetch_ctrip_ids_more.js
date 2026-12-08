// 批量：把库里缺携程ID的酒店，用携程 H5 联想接口反查成"详情页直达链接"
//
// 复用 scripts/fetch_ctrip_ids.js 的判定口径：
//   同城市 + 距离 ≤0.5km + 名称相似 ≥0.50   → 自动采用（A）
//   距离 ≤0.15km + 名称相似 ≥0.30           → 自动采用（A2，携程改了挂牌名）
//   其余一律不采用（宁可回退搜索页，也不给错链接）
//
// 用法：
//   node scripts/fetch_ctrip_ids_more.js --limit 20          # 抽样试跑，不写库
//   node scripts/fetch_ctrip_ids_more.js --out sql/19_ctrip_ids_more.sql
//   node scripts/fetch_ctrip_ids_more.js --apply             # 直接写库（默认只出 SQL）
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..');
const MYSQL = 'C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe';
const UA = 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1';

const args = process.argv.slice(2);
const argOf = (k, d) => { const i = args.indexOf(k); return i >= 0 ? args[i + 1] : d; };
const LIMIT = Number(argOf('--limit', 0)) || 0;
const OUT = argOf('--out', path.join(ROOT, 'sql/19_ctrip_ids_more.sql'));
const APPLY = args.includes('--apply');
const CONC = Number(argOf('--conc', 5));

function dbPassword() {
  const env = fs.readFileSync(path.join(ROOT, 'scripts/.env.local'), 'utf8');
  const m = env.match(/^\s*DB_PASSWORD\s*=\s*(.*)$/m);
  return (m ? m[1] : '').trim().replace(/^["']|["']$/g, '');
}
const PASS = process.env.DB_PASSWORD || dbPassword();

function mysqlQuery(sql) {
  return execFileSync(MYSQL, ['-h', '127.0.0.1', '-uroot', `-p${PASS}`, '--default-character-set=utf8mb4', '-N', '-B', '-e', sql, 'wenlv_tourism'], {
    encoding: 'utf8', maxBuffer: 64 * 1024 * 1024,
  });
}

// ---------- 名称归一化（与 fetch_ctrip_ids.js 完全一致） ----------
const NOISE = /[·•\.\-—_|｜/\\()（）\[\]【】{}<>《》"'“”‘’\s,，、:：;；!！?？+&＆@#￥$%^*=~`]/g;
const BRANDWORD = /酒店|宾馆|旅馆|公寓|客栈|民宿|度假|旅店|旅租|饭店|商务|精品|快捷|连锁|hostel|hotel|inn|apartment|oyo/g;
const coreName = s => String(s || '').replace(/（[^）]*）|\([^)]*\)/g, '').toLowerCase().replace(NOISE, '').replace(BRANDWORD, '');
function bigrams(s) { const m = new Map(); for (let i = 0; i < s.length - 1; i++) { const g = s.slice(i, i + 2); m.set(g, (m.get(g) || 0) + 1); } return m; }
function dice(a, b) {
  if (!a || !b) return 0;
  if (a === b) return 1;
  const A = bigrams(a), B = bigrams(b);
  let inter = 0, tot = 0;
  for (const [g, c] of A) { tot += c; if (B.has(g)) inter += Math.min(c, B.get(g)); }
  for (const [, c] of B) tot += c;
  return tot ? (2 * inter) / tot : 0;
}
function km(a, b, c, d) {
  if ([a, b, c, d].some(x => x == null || isNaN(x))) return null;
  const R = 6371, rad = x => x * Math.PI / 180;
  const dLat = rad(c - a), dLng = rad(d - b);
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(rad(a)) * Math.cos(rad(c)) * Math.sin(dLng / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(h));
}

async function suggest(keyword) {
  const u = 'https://m.ctrip.com/restapi/h5api/globalsearch/search?action=gsonline&source=globalonline&keyword='
    + encodeURIComponent(keyword) + '&t=' + Date.now();
  const r = await fetch(u, {
    headers: { 'User-Agent': UA, 'Accept': 'application/json, text/plain, */*', 'Referer': 'https://m.ctrip.com/', 'Accept-Language': 'zh-CN,zh;q=0.9' },
    signal: AbortSignal.timeout(15000),
  });
  if (!r.ok) throw new Error('HTTP ' + r.status);
  const j = await r.json();
  return (j.data || []).filter(x => x && x.type === 'hotel' && x.id);
}

function judge(h, c) {
  const d = dice(coreName(h.name), coreName(c.word || ''));
  const dist = km(h.lat, h.lng, c.lat, c.lon);
  const city = String(c.cityName || '').replace(/市$/, '');
  const sameCity = !!(city && (city.startsWith(h.city) || h.city.startsWith(city)));
  const near = dist != null && dist <= 0.5;
  const near2 = dist != null && dist <= 0.15;
  if (dist == null || dist > 5) return { grade: 'C', dist, dice: d, sameCity };
  if (near && sameCity && d >= 0.5) return { grade: 'A', dist, dice: d, sameCity };
  if (near2 && d >= 0.3) return { grade: 'A2', dist, dice: d, sameCity };
  return { grade: 'C', dist, dice: d, sameCity };
}

(async () => {
  const CITY = argOf('--city', '');
  const IDS = argOf('--ids', '');
  let sql = `SELECT id, name, city, lat, lng FROM hotel
              WHERE (ctrip_id IS NULL OR ctrip_id = '') AND deleted = 0
                AND lat IS NOT NULL AND lng IS NOT NULL`;
  if (CITY) sql += ` AND city = '${CITY.replace(/'/g, "''")}'`;
  if (IDS) sql += ` AND id IN (${IDS.split(',').map(Number).filter(Boolean).join(',')})`;
  sql += ` ORDER BY ${argOf('--order', 'id')}`;
  if (LIMIT) sql += ' LIMIT ' + LIMIT;
  const hotels = mysqlQuery(sql).trim().split('\n').filter(Boolean).map(line => {
    const [id, name, city, lat, lng] = line.split('\t');
    return { id: Number(id), name, city, lat: Number(lat), lng: Number(lng) };
  });
  console.log('待匹配酒店:', hotels.length);

  const results = [];
  let done = 0;
  const queue = hotels.slice();

  async function work(h) {
    const noParen = h.name.replace(/（[^）]*）|\([^)]*\)/g, '');
    const kws = [h.name];
    if (noParen && noParen !== h.name) kws.push(noParen);
    const noCity = noParen.replace(new RegExp('^' + h.city), '');
    if (noCity.length >= 3 && !kws.includes(noCity)) kws.push(noCity);

    const pool = new Map();
    for (const kw of kws.slice(0, 3)) {
      let cands = [];
      try { cands = await suggest(kw); } catch (e) { continue; }
      for (const c of cands) {
        if (!pool.has(String(c.id))) pool.set(String(c.id), { cand: c, v: judge(h, c) });
      }
      if ([...pool.values()].some(x => x.v.grade === 'A')) break;
    }
    const rank = { A: 2, A2: 1, C: 0 };
    const best = [...pool.values()].sort((x, y) =>
      (rank[y.v.grade] - rank[x.v.grade]) || (y.v.dice - x.v.dice) || ((x.v.dist ?? 99) - (y.v.dist ?? 99)))[0];

    results.push({
      id: h.id, name: h.name, city: h.city,
      grade: best ? best.v.grade : 'C',
      ctripId: best ? String(best.cand.id) : null,
      ctripWord: best ? best.cand.word : null,
      dist: best && best.v.dist != null ? +best.v.dist.toFixed(3) : null,
      dice: best ? +best.v.dice.toFixed(2) : 0,
    });
    if (++done % 50 === 0) {
      console.log(`  进度 ${done}/${hotels.length} | 采用 ${results.filter(r => r.grade !== 'C').length}`);
    }
  }

  await Promise.all(Array.from({ length: CONC }, async () => {
    while (queue.length) await work(queue.shift());
  }));

  const ok0 = results.filter(r => r.grade !== 'C');

  // ---------- 二次校验：抓详情页标题，跟酒店名比对 ----------
  // 联想接口给的候选偶尔是"同楼不同店"，所以采用前再确认一次页面标题。
  async function pageTitle(id) {
    const r = await fetch('https://hotels.ctrip.com/hotels/' + id + '.html', {
      headers: { 'User-Agent': UA, 'Accept-Language': 'zh-CN,zh;q=0.9' },
      signal: AbortSignal.timeout(20000),
    });
    const t = await r.text();
    const m = t.match(/<title>携程酒店-(.*?)预订/);
    return m ? m[1] : null;
  }

  let verified = 0, rejected = 0, unverified = 0;
  async function verifyOne(r) {
    try {
      const title = await pageTitle(r.ctripId);
      if (!title) { r.verify = 'no-title'; unverified++; return; }
      const a = coreName(r.name), b = coreName(title);
      const d = dice(a, b);
      const contained = a && b && (a.includes(b) || b.includes(a));
      if (d >= 0.4 || contained) { r.verify = 'ok'; r.titleName = title; verified++; }
      else { r.verify = 'mismatch'; r.titleName = title; rejected++; r.grade = 'C'; }
    } catch (e) {
      r.verify = 'fetch-error';
      unverified++;
    }
  }
  if (!args.includes('--no-verify')) {
    const vq = ok0.slice();
    await Promise.all(Array.from({ length: CONC }, async () => {
      while (vq.length) { await verifyOne(vq.shift()); if ((verified + rejected + unverified) % 200 === 0) console.log('  校验', verified + rejected + unverified, '/', ok0.length); }
    }));
    console.log(`  标题校验: 通过 ${verified} / 剔除 ${rejected} / 未取到 ${unverified}`);
  }

  const ok = results.filter(r => r.grade !== 'C');
  const esc = s => String(s == null ? '' : s).replace(/\\/g, '\\\\').replace(/'/g, "''");
  const pct = n => (n / results.length * 100).toFixed(1) + '%';

  const L = [];
  L.push('-- ============================================================');
  L.push('-- 携程酒店 ID / 预订直达链接补充（第二批：高德新增的 ' + results.length + ' 家）');
  L.push('-- 生成时间: ' + new Date().toISOString().slice(0, 19).replace('T', ' '));
  L.push('-- 数据来源: 携程 H5 联想接口 m.ctrip.com/restapi/h5api/globalsearch（无需登录）');
  L.push('-- 判定: 同城 + 距离≤0.5km + 名称相似≥0.5（或 ≤0.15km + ≥0.3），');
  L.push('--       并对每个命中项抓取详情页标题做二次校验，名称不符的直接剔除');
  L.push('-- 采用 ' + ok.length + ' 家（' + pct(ok.length) + '），其余保留搜索页兜底');
  L.push('-- 幂等：只更新仍然没有 ctrip_id 的行');
  L.push('-- ============================================================');
  L.push('USE `wenlv_tourism`;');
  L.push('');
  L.push('-- ---------- 回填 ----------');
  for (const r of ok) {
    const url = 'https://hotels.ctrip.com/hotels/' + r.ctripId + '.html';
    L.push(`UPDATE \`hotel\` SET \`ctrip_id\`='${esc(r.ctripId)}', \`ctrip_url\`='${esc(url)}', \`meituan_url\`='${esc(url)}'`
      + ` WHERE \`id\`=${r.id} AND (\`ctrip_id\` IS NULL OR \`ctrip_id\`='');`);
  }
  L.push('');
  L.push('-- ---------- 校验 ----------');
  L.push('SELECT COUNT(*) AS total, COUNT(`ctrip_id`) AS with_ctrip,');
  L.push('       ROUND(COUNT(`ctrip_id`)/COUNT(*)*100, 1) AS pct');
  L.push('FROM `hotel` WHERE `deleted` = 0;');

  fs.mkdirSync(path.dirname(OUT), { recursive: true });
  fs.writeFileSync(OUT, L.join('\n') + '\n');
  fs.writeFileSync(OUT.replace(/\.sql$/, '.json'), JSON.stringify({ total: results.length, adopted: ok.length, results }, null, 1));

  console.log('\n=== 结果 ===');
  console.log(`总数 ${results.length} | A ${results.filter(r => r.grade === 'A').length} | A2 ${results.filter(r => r.grade === 'A2').length} | 未匹配 ${results.filter(r => r.grade === 'C').length}`);
  console.log('采用率:', pct(ok.length), '| SQL ->', OUT);

  if (APPLY) {
    console.log('写库中...');
    const body = L.filter(l => l.startsWith('UPDATE')).join('\n');
    mysqlQuery(body);
    console.log('写库完成');
  }
})();
