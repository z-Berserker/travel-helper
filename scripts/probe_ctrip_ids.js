/**
 * 探测：用 Bing 搜索反查高德酒店名对应的携程 hotelId。
 * 用法：node probe_ctrip_ids.js [limit] [offset]
 * 输出：probe_result.json
 */
const fs = require('fs');
const https = require('https');

const path = require('path');
const ROOT = path.resolve(__dirname, '..');
const SQL = ROOT + '/sql/07_real_hotels.sql';
const OUT = path.join(__dirname, 'probe_result.json');
const UA = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124 Safari/537.36';

function parseHotels() {
  const sql = fs.readFileSync(SQL, 'utf8');
  const re = /^\s*\('([^']+)',\s*'([^']+)'/gm;
  const list = [];
  let m;
  while ((m = re.exec(sql))) list.push({ name: m[1], city: m[2] });
  return list;
}

function get(u, cb, depth) {
  depth = depth || 0;
  if (depth > 4) return cb(null);
  const req = https.get(u, { headers: { 'User-Agent': UA, 'Accept-Language': 'zh-CN,zh;q=0.9' } }, res => {
    let rb = '';
    res.on('data', d => { if (rb.length < 120000) rb += d; });
    res.on('end', () => {
      if (res.statusCode >= 300 && res.statusCode < 400 && res.headers.location) {
        return get(new URL(res.headers.location, u).href, cb, depth + 1);
      }
      cb({ status: res.statusCode, body: rb });
    });
  });
  req.on('error', () => cb(null));
  req.setTimeout(15000, () => { req.destroy(); cb(null); });
}

function coreName(name) {
  return name.replace(/[（(].*?[）)]/g, '').trim();
}

function searchBing(hotel, cb) {
  const q = encodeURIComponent('site:hotels.ctrip.com/hotels ' + hotel.name);
  get('https://www.bing.com/search?q=' + q + '&setlang=zh-CN', r => {
    if (!r) return cb(null);
    // 提取详情页链接 + 锚文本
    const results = [];
    const re = /hotels\.ctrip\.com\/hotels\/(\d{4,})\.html(?:[^>]*?)>([\s\S]{0,400}?)<\/a>/g;
    let m;
    while ((m = re.exec(r.body))) {
      const title = m[2].replace(/<[^>]+>/g, '').replace(/&[^;]+;/g, '').replace(/\s+/g, ' ').trim();
      results.push({ id: m[1], title });
    }
    // 去重
    const uniq = [];
    const seen = new Set();
    for (const x of results) {
      if (!seen.has(x.id)) { seen.add(x.id); uniq.push(x); }
    }
    cb(uniq.slice(0, 6));
  });
}

function verifyTitle(id, cb) {
  get('https://hotels.ctrip.com/hotels/' + id + '.html', r => {
    if (!r) return cb(null);
    const m = r.body.match(/<title[^>]*>([^<]*)<\/title>/i);
    cb(m ? m[1].replace(/\s+/g, ' ').trim() : null);
  });
}

function score(hotel, title) {
  if (!title) return 0;
  const cn = coreName(hotel.name);
  const t = title.replace(/[（(].*?[）)]/g, '');
  if (t.includes(cn) || cn.includes(t.replace(/预订.*$/, ''))) return 3;
  const first = cn.slice(0, 4);
  if (first.length >= 3 && t.includes(first)) return 2;
  if (t.includes(cn.slice(0, 2))) return 1;
  return 0;
}

(async () => {
  const limit = parseInt(process.argv[2] || '20', 10);
  const offset = parseInt(process.argv[3] || '0', 10);
  const hotels = parseHotels().slice(offset, offset + limit);
  console.log('total probe:', hotels.length, 'offset', offset);
  const out = [];
  for (let i = 0; i < hotels.length; i++) {
    const h = hotels[i];
    const results = await new Promise(res => searchBing(h, res));
    if (!results || results.length === 0) {
      out.push({ ...h, id: null, why: 'bing_no_result' });
      console.log('[' + (i + 1) + '/' + hotels.length + '] ' + h.name + ' -> NO RESULT');
      continue;
    }
    // 优先用锚文本打分，分数相同再抓详情页验证
    let best = null;
    for (const r of results) {
      const s = score(h, r.title);
      if (!best || s > best.s) best = { ...r, s };
    }
    if (best.s < 1) {
      // 锚文本不匹配，抓详情页 title 再判
      const t = await new Promise(res => verifyTitle(best.id, res));
      const s = score(h, t);
      best = { ...best, detailTitle: t, s };
    }
    const ok = best.s >= 1;
    out.push({ ...h, id: ok ? best.id : null, why: ok ? 'ok' : 'name_mismatch', candidates: results.slice(0, 3), best });
    console.log('[' + (i + 1) + '/' + hotels.length + '] ' + h.name + ' -> ' + (ok ? best.id + ' (' + (best.detailTitle || best.title).slice(0, 30) + ')' : 'MISMATCH: ' + JSON.stringify(results.slice(0, 2))));
    await new Promise(r => setTimeout(r, 250));
  }
  fs.writeFileSync(OUT, JSON.stringify(out, null, 2));
  const hit = out.filter(x => x.id).length;
  console.log('=== HIT RATE: ' + hit + '/' + out.length + ' = ' + (100 * hit / out.length).toFixed(1) + '%');
})();
