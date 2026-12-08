// 批量：高德 POI 酒店名 → 携程酒店ID/直达链接（v2）
// 规则：地理距离为硬约束，名称相似度作佐证
//   自动采用 A : 同城市 + 距离≤0.5km + 名称相似≥0.5
//   自动采用 A2: 距离≤0.15km + 名称相似≥0.30（同一栋楼，携程改了挂牌名）
//   人工复核 B : 距离≤1km + 相似≥0.30；或 相似≥0.9 + 距离≤5km
//   其余不入库
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..'); // 项目根：跟随脚本位置，不依赖绝对路径
const SRC = ROOT + '/sql/07_real_hotels.sql';
const OUTDIR = ROOT + '/dataset/ctrip-match';
const OUT_JSON = OUTDIR + '/ctrip-match.json';
const OUT_SQL = ROOT + '/sql/15_ctrip_hotels.sql';
const OUT_MD = OUTDIR + '/report.md';

const UA = 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1';

// ---------- 解析 07_real_hotels.sql ----------
function parseHotels(sql) {
  const out = [];
  for (const line of sql.split(/\r?\n/)) {
    const t = line.trim();
    if (!t.startsWith("('")) continue;
    const vals = [];
    let i = 1;
    while (i < t.length) {
      const ch = t[i];
      if (ch === ' ' || ch === '\t' || ch === '\r') { i++; continue; }
      if (ch === "'") {
        let v = ''; i++;
        while (i < t.length) {
          if (t[i] === '\\') { v += t[i + 1]; i += 2; continue; }
          if (t[i] === "'" && t[i + 1] === "'") { v += "'"; i += 2; continue; }
          if (t[i] === "'") { i++; break; }
          v += t[i]; i++;
        }
        vals.push(v);
      } else if (ch === ',') { i++; }
      else {
        let v = ''; while (i < t.length && t[i] !== ',' && t[i] !== ')') { v += t[i]; i++; }
        vals.push(v.trim());
      }
      if (t[i] === ')') break;
    }
    if (vals.length < 4) continue;
    const floats = vals.filter(v => /^-?\d{2,3}\.\d{4,8}$/.test(v));
    let lat = null, lng = null;
    if (floats.length >= 2) { lat = parseFloat(floats[floats.length - 2]); lng = parseFloat(floats[floats.length - 1]); }
    out.push({ name: vals[0], city: vals[1], address: vals[2], lat, lng });
  }
  return out;
}

// ---------- 名称归一化 ----------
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
  else if (dist == null && d >= 0.9 && sameCity) { grade = 'B'; reason = '无坐标+名近全同' }
  else { grade = 'C'; reason = '不满足阈值'; }

  return { grade, dice: +d.toFixed(2), distKm: dist == null ? null : +dist.toFixed(3), sameCity, reason };
}

(async () => {
  const hotels = parseHotels(fs.readFileSync(SRC, 'utf8'));
  console.log('酒店总数:', hotels.length);

  const results = [];
  let done = 0;
  const CONC = 4;

  async function work(h) {
    const noParen = h.name.replace(/（[^）]*）|\([^)]*\)/g, '');
    const kws = [h.name];
    if (noParen && noParen !== h.name) kws.push(noParen);
    const noCity = noParen.replace(new RegExp('^' + h.city), '');
    if (noCity && noCity.length >= 3 && !kws.includes(noCity)) kws.push(noCity);

    const pool = new Map(); // id -> {cand, judge, kw}
    for (const kw of kws.slice(0, 3)) {
      let cands = [];
      try { cands = await suggest(kw); } catch (e) { continue; }
      for (const c of cands) {
        if (!pool.has(String(c.id))) {
          const v = judge(h, c);
          pool.set(String(c.id), { cand: c, v, kw });
        }
      }
      // 已有 A 级就停
      if ([...pool.values()].some(x => x.v.grade === 'A')) break;
    }

    const rank = { A: 3, A2: 2, B: 1, C: 0 };
    const arr = [...pool.values()].sort((x, y) => (rank[y.v.grade] - rank[x.v.grade]) || (y.v.dice - x.v.dice) || ((x.v.distKm ?? 99) - (y.v.distKm ?? 99)));
    const top = arr[0];

    results.push({
      name: h.name, city: h.city,
      grade: top ? top.v.grade : 'C',
      adopt: top ? (top.v.grade === 'A' || top.v.grade === 'A2') : false,
      ctripId: top ? String(top.cand.id) : null,
      ctripWord: top ? top.cand.word : null,
      ctripCity: top ? top.cand.cityName : null,
      ctripCityId: top ? top.cand.cityId : null,
      distKm: top ? top.v.distKm : null,
      dice: top ? top.v.dice : 0,
      reason: top ? top.v.reason : '无候选',
      candidates: arr.slice(0, 4).map(x => ({ id: x.cand.id, word: x.cand.word, city: x.cand.cityName, distKm: x.v.distKm, dice: x.v.dice, grade: x.v.grade })),
    });
    if (++done % 20 === 0) console.log('  进度', done + '/' + hotels.length, '| 已采用', results.filter(r => r.adopt).length);
  }

  const queue = hotels.slice();
  await Promise.all(Array.from({ length: CONC }, async () => {
    while (queue.length) await work(queue.shift());
  }));

  const A = results.filter(r => r.grade === 'A');
  const A2 = results.filter(r => r.grade === 'A2');
  const B = results.filter(r => r.grade === 'B');
  const C = results.filter(r => r.grade === 'C');

  fs.mkdirSync(OUTDIR, { recursive: true });
  fs.writeFileSync(OUT_JSON, JSON.stringify({
    generatedAt: new Date().toISOString(),
    source: 'm.ctrip.com/restapi/h5api/globalsearch/search',
    total: hotels.length, adopted: A.length + A2.length,
    A: A.length, A2: A2.length, B: B.length, C: C.length,
    results,
  }, null, 2));

  const esc = s => String(s == null ? '' : s).replace(/\\/g, '\\\\').replace(/'/g, "''");
  const ts = new Date().toISOString().slice(0, 19).replace('T', ' ');
  const L = [];
  L.push('-- ============================================================');
  L.push('-- 携程酒店 ID / 预订直达链接补充');
  L.push('-- 生成时间: ' + ts);
  L.push('-- 数据来源: 携程 H5 联想接口 m.ctrip.com/restapi/h5api/globalsearch（无需登录）');
  L.push('-- 匹配策略: 经纬度距离为硬约束 + 名称相似度佐证');
  L.push('--   自动采用 ' + (A.length + A2.length) + ' 家（A级 ' + A.length + ' + A2级 ' + A2.length + '）');
  L.push('--   待人工复核 ' + B.length + ' 家（见文件末尾注释，默认不执行）');
  L.push('--   无法匹配 ' + C.length + ' 家');
  L.push('-- 幂等：字段已存在则跳过；按 名称+城市 定向 UPDATE');
  L.push('-- ============================================================');
  L.push('');
  L.push('USE `wenlv_tourism`;');
  L.push('');
  L.push('-- ---------- 1. 增加携程字段 ----------');
  for (const [col, def, cmt, after] of [
    ['ctrip_id', 'VARCHAR(32) DEFAULT NULL', '携程酒店ID', 'meituan_url'],
    ['ctrip_url', 'VARCHAR(500) DEFAULT NULL', '携程预订直达链接', 'ctrip_id'],
  ]) {
    L.push("SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS");
    L.push("             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND COLUMN_NAME='" + col + "');");
    L.push("SET @sql := IF(@col=0, 'ALTER TABLE `hotel` ADD COLUMN `" + col + "` " + def + " COMMENT ''" + cmt + "'' AFTER `" + after + "`', 'SELECT 1');");
    L.push('PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;');
    L.push('');
  }
  L.push('-- ---------- 2. 回填携程ID与直达链接 ----------');
  for (const r of [...A, ...A2]) {
    const url = 'https://hotels.ctrip.com/hotel/' + r.ctripId + '.html' + (r.ctripCityId ? '?cityid=' + r.ctripCityId : '');
    L.push("UPDATE `hotel` SET `ctrip_id`='" + esc(r.ctripId) + "', `ctrip_url`='" + esc(url) + "' WHERE `name`='" + esc(r.name) + "' AND `city`='" + esc(r.city) + "';");
  }
  L.push('');
  L.push('-- ---------- 3. 校验 ----------');
  L.push('SELECT COUNT(*) AS total, COUNT(`ctrip_id`) AS with_ctrip,');
  L.push('       ROUND(COUNT(`ctrip_id`)/COUNT(*)*100,1) AS pct');
  L.push('FROM `hotel`;');
  if (B.length) {
    L.push('');
    L.push('-- ---------- 附：待人工复核清单（确认后可手工执行） ----------');
    for (const r of B) {
      const url = 'https://hotels.ctrip.com/hotel/' + r.ctripId + '.html' + (r.ctripCityId ? '?cityid=' + r.ctripCityId : '');
      L.push('-- [' + r.reason + '] ' + r.name + ' => ' + r.ctripWord + ' (' + r.distKm + 'km)');
      L.push("-- UPDATE `hotel` SET `ctrip_id`='" + esc(r.ctripId) + "', `ctrip_url`='" + esc(url) + "' WHERE `name`='" + esc(r.name) + "' AND `city`='" + esc(r.city) + "';");
    }
  }
  fs.writeFileSync(OUT_SQL, L.join('\n'));

  // 报告
  const md = [];
  md.push('# 携程酒店 ID 补全报告');
  md.push('');
  md.push('| 指标 | 数量 | 占比 |');
  md.push('|---|---|---|');
  const pct = n => (n / hotels.length * 100).toFixed(1) + '%';
  md.push('| 酒店总数 | ' + hotels.length + ' | 100% |');
  md.push('| **已自动匹配** | **' + (A.length + A2.length) + '** | **' + pct(A.length + A2.length) + '** |');
  md.push('| └ A 级（同名+同城+≤500m） | ' + A.length + ' | ' + pct(A.length) + ' |');
  md.push('| └ A2 级（同点位≤150m，携程改名） | ' + A2.length + ' | ' + pct(A2.length) + ' |');
  md.push('| 待人工复核 | ' + B.length + ' | ' + pct(B.length) + ' |');
  md.push('| 未匹配 | ' + C.length + ' | ' + pct(C.length) + ' |');
  md.push('');
  md.push('判定规则：以携程返回坐标与原高德坐标的**实际距离**为硬约束，名称相似度（二元组 Dice 系数）为佐证。');
  md.push('距离 >5km 一律拒绝，避免"同名不同城/同品牌不同分店"的错配。');
  md.push('');
  md.push('## 待人工复核（' + B.length + '）');
  md.push('');
  md.push('| 原酒店名 | 城市 | 携程候选 | 携程城市 | 距离 | 名似 | 说明 |');
  md.push('|---|---|---|---|---|---|---|');
  for (const r of B) md.push('| ' + r.name + ' | ' + r.city + ' | ' + (r.ctripWord || '-') + ' | ' + (r.ctripCity || '-') + ' | ' + (r.distKm == null ? '-' : r.distKm + 'km') + ' | ' + r.dice + ' | ' + r.reason + ' |');
  md.push('');
  md.push('## 未匹配（' + C.length + '）');
  md.push('');
  md.push('携程联想接口未返回该酒店（多为中小旅馆，携程无收录），保留美团链接兜底。');
  md.push('');
  for (const r of C) md.push('- ' + r.name + '（' + r.city + '）');
  fs.writeFileSync(OUT_MD, md.join('\n'));

  console.log('\n=== 结果 ===');
  console.log('总数 ' + hotels.length + ' | A ' + A.length + ' | A2 ' + A2.length + ' | B ' + B.length + ' | C ' + C.length);
  console.log('采用率:', pct(A.length + A2.length));
})();
