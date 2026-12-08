// 从数据库批量反查：缺携程详情页链接的酒店 → 携程 hotelId（沿用 fetch_ctrip_ids.js 的"以前的方法"）
// ============================================================
// 数据源：直接读数据库（区别于旧脚本读 sql/07 静态文件），
//        只处理 meituan_url 不是详情页直链的酒店（旧 H5 搜索链接 / 空）。
// 接口：携程移动端公开联想接口（globalsearch），无需鉴权。
// 校验：与旧脚本完全一致的四道规则——
//   A : 同城市 + 距离≤0.5km + 名称相似度≥0.5        → 采用
//   A2: 距离≤0.15km + 名称相似度≥0.30（同楼改牌）   → 采用
//   B / C：人工复核级，不写库
// 断点续传：dataset/ctrip-match/db-progress.json，重跑自动跳过已完成酒店。
// 产出：sql/26_ctrip_db_update.sql（UPDATE 语句，跑完用 mysql 客户端导入）
//       dataset/ctrip-match/ctrip-db-match.json（全量明细）
// 用法：node scripts/fetch_ctrip_db.js [--limit=N] [--rebuild]
//   --limit=N  只跑前 N 家（试跑验证用）
//   --rebuild  忽略断点，从头跑
// ============================================================
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..');
const OUTDIR = path.join(ROOT, 'dataset', 'ctrip-match');
const PROGRESS = path.join(OUTDIR, 'db-progress.json');
const OUT_JSON = path.join(OUTDIR, 'ctrip-db-match.json');
const OUT_SQL = path.join(ROOT, 'sql', '26_ctrip_db_update.sql');

const MYSQL = 'C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe';
const DB = { host: 'localhost', port: 3306, user: 'root', pwd: process.env.MYSQL_PWD || '123456', tourism: 'wenlv_tourism' };

const UA = 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1';

// ---------- 命令行参数 ----------
let LIMIT = 0, REBUILD = false;
for (const a of process.argv.slice(2)) {
  const m = a.match(/^--limit=(\d+)$/); if (m) LIMIT = +m[1];
  if (a === '--rebuild') REBUILD = true;
}

// ---------- 从数据库读缺链接酒店 ----------
function loadFromDb() {
  const env = { ...process.env, MYSQL_PWD: DB.pwd };
  const sql = `SELECT id, name, city, lat, lng FROM hotel WHERE deleted = 0 AND (meituan_url IS NULL OR meituan_url = '' OR meituan_url NOT LIKE 'https://hotels.ctrip.com/hotels/%.html') ORDER BY id`;
  const out = execFileSync(MYSQL, ['-h', DB.host, '-P', String(DB.port), '-u', DB.user, '--default-character-set=utf8mb4', '-N', '-B', '-e', sql, DB.tourism], { env, encoding: 'utf8', maxBuffer: 64 * 1024 * 1024 });
  const rows = [];
  for (const line of out.split(/\r?\n/)) {
    if (!line.trim()) continue;
    const [id, name, city, lat, lng] = line.split('\t');
    rows.push({ id: +id, name, city, lat: lat && lat !== 'NULL' ? +lat : null, lng: lng && lng !== 'NULL' ? +lng : null });
  }
  return rows;
}

// ---------- 名称归一化与相似度（与旧脚本一致） ----------
const NOISE = /[·•\.\-—_|｜/\\()（）\[\]【】{}<>《》"'“”‘’\s,，、:：;；!！?？+&＆@#￥$%^*=~`]/g;
const BRANDWORD = /酒店|宾馆|旅馆|公寓|客栈|民宿|度假|旅店|旅租|饭店|商务|精品|快捷|连锁|hostel|hotel|inn|apartment|oyo/g;
function coreName(s) {
  return String(s || '')
    .replace(/（[^）]*）|\([^)]*\)/g, '')
    .toLowerCase()
    .replace(NOISE, '')
    .replace(BRANDWORD, '');
}
function bigrams(s) {
  const m = new Map();
  for (let i = 0; i < s.length - 1; i++) { const g = s.slice(i, i + 2); m.set(g, (m.get(g) || 0) + 1); }
  return m;
}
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

// ---------- 携程联想接口 ----------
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
  const hn = coreName(h.name), cn = coreName(c.word || '');
  const d = dice(hn, cn);
  const dist = km(h.lat, h.lng, c.lat, c.lon);
  const sameCity = !!(c.cityName && (String(c.cityName).startsWith(h.city) || h.city.startsWith(String(c.cityName).replace(/市$/, ''))));

  let grade = 'C', reason = '';
  const near = dist != null && dist <= 0.5;
  const near2 = dist != null && dist <= 0.15;
  if (dist != null && dist > 5) { grade = 'C'; reason = '距离 ' + dist.toFixed(1) + 'km 过远'; }
  else if (near && sameCity && d >= 0.5) { grade = 'A'; reason = '同城市+同名+' + (dist * 1000).toFixed(0) + 'm'; }
  else if (near2 && d >= 0.3) { grade = 'A2'; reason = '同点位(携程改名)' + (dist * 1000).toFixed(0) + 'm+名似' + d.toFixed(2); }
  else if (dist != null && dist <= 1 && d >= 0.3) { grade = 'B'; reason = '1km内名似' + d.toFixed(2); }
  else if (d >= 0.9 && dist != null && dist <= 5 && sameCity) { grade = 'B'; reason = '名近全同但分店可能不同(' + dist.toFixed(1) + 'km)'; }
  else if (dist == null && d >= 0.9 && sameCity) { grade = 'B'; reason = '无坐标+名近全同'; }
  else { grade = 'C'; reason = '不满足阈值'; }

  return { grade, dice: +d.toFixed(2), distKm: dist == null ? null : +dist.toFixed(3), sameCity, reason };
}

// ---------- 主流程 ----------
(async () => {
  const hotels = loadFromDb();
  console.log('数据库中缺携程详情页链接的酒店:', hotels.length, '家' + (LIMIT ? `（本次只跑前 ${LIMIT} 家）` : ''));

  let progress = { done: {} };
  if (!REBUILD && fs.existsSync(PROGRESS)) {
    try { progress = JSON.parse(fs.readFileSync(PROGRESS, 'utf8')); console.log('断点续传：已有', Object.keys(progress.done).length, '家历史结果'); } catch { progress = { done: {} }; }
  }

  const results = [];
  for (const h of hotels) {
    const prev = progress.done[String(h.id)];
    if (prev) { results.push(prev); continue; }
    results.push({ pending: h });
  }
  const todo = results.filter(r => r.pending).map(r => r.pending).slice(0, LIMIT || undefined);
  console.log('待反查:', todo.length, '家 | 已完成:', results.length - todo.length, '家');

  let done = todo.length;
  const CONC = 4;

  async function work(h) {
    // 关键词：原名 → 去括号名（命中 A 就提前停）
    const noParen = h.name.replace(/（[^）]*）|\([^)]*\)/g, '');
    const kws = [h.name];
    if (noParen && noParen !== h.name) kws.push(noParen);

    const pool = new Map();
    for (const kw of kws.slice(0, 2)) {
      let cands = [];
      try { cands = await suggest(kw); } catch (e) { continue; }
      for (const c of cands) {
        if (!pool.has(String(c.id))) pool.set(String(c.id), { cand: c, v: judge(h, c), kw });
      }
      if ([...pool.values()].some(x => x.v.grade === 'A')) break;
    }

    const rank = { A: 3, A2: 2, B: 1, C: 0 };
    const arr = [...pool.values()].sort((x, y) => (rank[y.v.grade] - rank[x.v.grade]) || (y.v.dice - x.v.dice) || ((x.v.distKm ?? 99) - (x.v.distKm ?? 99)));
    const top = arr[0];

    const rec = {
      id: h.id, name: h.name, city: h.city,
      grade: top ? top.v.grade : 'C',
      adopt: top ? (top.v.grade === 'A' || top.v.grade === 'A2') : false,
      ctripId: top ? String(top.cand.id) : null,
      ctripWord: top ? top.cand.word : null,
      ctripCity: top ? top.cand.cityName : null,
      distKm: top ? top.v.distKm : null,
      dice: top ? top.v.dice : 0,
      reason: top ? top.v.reason : '无候选',
    };
    progress.done[String(h.id)] = rec;
    results.push(rec);
    if (--done % 100 === 0) {
      console.log('  进度剩余', done, '| 累计采用', results.filter(r => r.adopt).length);
      fs.mkdirSync(OUTDIR, { recursive: true });
      fs.writeFileSync(PROGRESS, JSON.stringify(progress));
    }
    return rec;
  }

  const queue = todo.slice();
  await Promise.all(Array.from({ length: CONC }, async () => {
    while (queue.length) { const h = queue.shift(); if (h) await work(h).catch(() => { }); }
  }));

  fs.mkdirSync(OUTDIR, { recursive: true });
  fs.writeFileSync(PROGRESS, JSON.stringify(progress));
  fs.writeFileSync(OUT_JSON, JSON.stringify({ generatedAt: new Date().toISOString(), total: results.length, ...stats(results), results }, null, 2));

  // 生成 UPDATE SQL（仅 A/A2 采用项）
  const adopted = results.filter(r => r.adopt && r.ctripId);
  const lines = ['-- 自动生成：scripts/fetch_ctrip_db.js（携程联想接口反查，A/A2 级采用）', '-- 导入：mysql -uroot -p wenlv_tourism < sql/26_ctrip_db_update.sql'];
  for (const r of adopted) {
    const url = `https://hotels.ctrip.com/hotels/${r.ctripId}.html`;
    const name = (r.ctripWord || '').replace(/\\/g, '\\\\').replace(/'/g, "''");
    lines.push(`UPDATE hotel SET meituan_url = '${url}', ctrip_id = '${r.ctripId}', ctrip_url = '${url}' WHERE id = ${r.id}; -- ${r.name} → ${name} (${r.grade})`);
  }
  fs.writeFileSync(OUT_SQL, lines.join('\n') + '\n');

  const s = stats(results);
  console.log('---- 完成 ----');
  console.log('总数', s.total, '| A', s.A, '| A2', s.A2, '| B', s.B, '| C', s.C, '| 采用写库', s.adopted);
  console.log('SQL 已生成:', OUT_SQL);
  console.log('明细 JSON :', OUT_JSON);

  function stats(rs) {
    const rs2 = rs.filter(r => !r.pending);
    return {
      total: rs2.length,
      A: rs2.filter(r => r.grade === 'A').length,
      A2: rs2.filter(r => r.grade === 'A2').length,
      B: rs2.filter(r => r.grade === 'B').length,
      C: rs2.filter(r => r.grade === 'C').length,
      adopted: rs2.filter(r => r.adopt).length,
    };
  }
})();
