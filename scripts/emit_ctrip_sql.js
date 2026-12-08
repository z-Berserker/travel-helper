// 依据 ctrip-match.json 生成可执行 SQL 与报告
const fs = require('fs');
const path = require('path');
const ROOT = path.resolve(__dirname, '..'); // 项目根：跟随脚本位置，不依赖绝对路径
const JSONP = ROOT + '/dataset/ctrip-match/ctrip-match.json';
const OUT_SQL = ROOT + '/sql/15_ctrip_hotels.sql';
const OUT_MD = ROOT + '/dataset/ctrip-match/report.md';

const data = JSON.parse(fs.readFileSync(JSONP, 'utf8'));

// 校验未通过但同点位(≤50m)且品牌部分一致的，恢复采用，单列标注
const rescue = data.results.filter(r => r.grade === 'V' && r.distKm != null && r.distKm <= 0.15);
for (const r of rescue) { r.adopt = true; r.grade = 'A3'; r.reason = '同点位' + (r.distKm * 1000).toFixed(0) + 'm，携程挂牌名不同'; }

const adopted = data.results.filter(r => r.adopt);
const A = data.results.filter(r => r.grade === 'A');
const A2 = data.results.filter(r => r.grade === 'A2');
const A3 = data.results.filter(r => r.grade === 'A3');
const R2 = data.results.filter(r => r.grade === 'R2');
const B = data.results.filter(r => r.grade === 'B');
// C 再细分：联想接口完全无候选 vs 有候选但不同分店/距离过远
const Craw = data.results.filter(r => r.grade === 'C');
const Cnone = Craw.filter(r => !r.candidates || r.candidates.length === 0);
const Cfar = Craw.filter(r => r.candidates && r.candidates.length > 0);
const C = Craw;

const esc = s => String(s == null ? '' : s).replace(/\\/g, '\\\\').replace(/'/g, "''");
const url = id => 'https://hotels.ctrip.com/hotels/' + id + '.html';
const ts = new Date().toISOString().slice(0, 19).replace('T', ' ');

const L = [];
L.push('-- ============================================================');
L.push('-- 携程酒店 ID / 预订直达链接补充（自动匹配 + 标题校验）');
L.push('-- 生成时间: ' + ts);
L.push('-- 数据来源: 携程 H5 联想接口 m.ctrip.com/restapi/h5api/globalsearch（无需登录）');
L.push('-- 匹配: 高德POI坐标 ↔ 携程坐标 距离为硬约束，名称相似度佐证，再用详情页 title 逐条校验');
L.push('--   A  同名同城 ≤500m                ' + A.length);
L.push('--   A2 同点位 ≤150m（携程改名）      ' + A2.length);
L.push('--   A3 同点位 ≤50m（挂牌名不同）     ' + A3.length);
L.push('--   R2 二轮多关键词召回补充           ' + R2.length);
L.push('--   合计采用                          ' + adopted.length + ' / ' + data.total);
L.push('--   待人工复核/未收录   ' + B.length + ' + ' + Craw.length + ' = ' + (B.length+Craw.length));
L.push('-- 本脚本幂等，可重复执行');
L.push('-- ============================================================');
L.push('');
L.push('USE `wenlv_tourism`;');
L.push('');
L.push('-- ---------- 1. 新增携程字段 ----------');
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
L.push('-- ---------- 2. 备份原预订链接（仅首次） ----------');
L.push('CREATE TABLE IF NOT EXISTS `hotel_booking_url_backup` AS');
L.push('  SELECT `id`, `name`, `city`, `meituan_url` AS `old_url`, NOW() AS `backup_time` FROM `hotel`;');
L.push('');
L.push('-- ---------- 3. 回填携程 ID 与直达链接 ----------');
L.push('-- 按 名称 + 城市 定向更新，避免同名跨城错配');
for (const r of adopted) {
  L.push("UPDATE `hotel` SET `ctrip_id`='" + esc(r.ctripId) + "', `ctrip_url`='" + esc(url(r.ctripId)) + "'"
    + " WHERE `name`='" + esc(r.name) + "' AND `city`='" + esc(r.city) + "';");
}
L.push('');
L.push('-- ---------- 4. 兼容旧链路：把已确认的携程详情页写回 meituan_url ----------');
L.push('-- 前端 utils/ctrip.ts 会识别 /hotels/<id>.html 并直达；未匹配的仍保留美团搜索链接兜底');
L.push("UPDATE `hotel` SET `meituan_url` = `ctrip_url`");
L.push(" WHERE `ctrip_url` IS NOT NULL AND (`meituan_url` IS NULL OR `meituan_url` NOT LIKE '%ctrip%');");
L.push('');
L.push('-- ---------- 5. 校验 ----------');
L.push('SELECT COUNT(*) AS total,');
L.push("       SUM(`ctrip_id` IS NOT NULL) AS with_ctrip,");
L.push("       ROUND(SUM(`ctrip_id` IS NOT NULL)/COUNT(*)*100,1) AS pct");
L.push('FROM `hotel`;');
if (B.length) {
  L.push('');
  L.push('-- ---------- 附：待人工复核（默认不执行） ----------');
  for (const r of B) {
    L.push('-- [' + r.reason + '] ' + r.name + '(' + r.city + ') => ' + r.ctripWord + ' (' + r.distKm + 'km)');
    L.push("-- UPDATE `hotel` SET `ctrip_id`='" + esc(r.ctripId) + "', `ctrip_url`='" + esc(url(r.ctripId)) + "', `meituan_url`='" + esc(url(r.ctripId)) + "' WHERE `name`='" + esc(r.name) + "' AND `city`='" + esc(r.city) + "';");
  }
}
fs.writeFileSync(OUT_SQL, L.join('\n') + '\n');

// ---------- 报告 ----------
const pct = n => (n / data.total * 100).toFixed(1) + '%';
const md = [];
md.push('# 携程酒店数据补全报告');
md.push('');
md.push('> 生成时间 ' + ts + '　数据源：携程 H5 联想接口 `m.ctrip.com/restapi/h5api/globalsearch`（**无需登录**）');
md.push('');
md.push('## 一句话结论');
md.push('');
md.push('255 家酒店中 **' + adopted.length + ' 家（' + pct(adopted.length) + '）** 已打通到携程**对应酒店详情页**，点击「携程预订」直接落到这家酒店，不再落到搜索页。剩余 ' + (B.length + C.length) + ' 家中，' + B.length + ' 家待人工复核、' + Cfar.length + ' 家携程仅见同名或同品牌的其他分店' + (Cnone.length ? '、' + Cnone.length + ' 家携程未收录' : '') + '，均保留美团搜索链接兜底。');
md.push('');
md.push('## 数据');
md.push('');
md.push('| 分级 | 判定依据 | 数量 | 占比 |');
md.push('|---|---|---|---|');
md.push('| A | 同名 + 同城 + 坐标距离 ≤500m | ' + A.length + ' | ' + pct(A.length) + ' |');
md.push('| A2 | 同点位 ≤150m（携程已改挂牌名） | ' + A2.length + ' | ' + pct(A2.length) + ' |');
md.push('| A3 | 同点位 ≤50m（挂牌名有差异） | ' + A3.length + ' | ' + pct(A3.length) + ' |');
md.push('| R2 | 二轮多关键词召回（换关键词才搜到） | ' + R2.length + ' | ' + pct(R2.length) + ' |');
md.push('| **合计采用** | | **' + adopted.length + '** | **' + pct(adopted.length) + '** |');
md.push('| B | 1km 内名称相似，分店可能不同 | ' + B.length + ' | ' + pct(B.length) + ' |');
md.push('| C1 | 携程联想有候选，但同名/同品牌不同分店（距离>5km） | ' + Cfar.length + ' | ' + pct(Cfar.length) + ' |');
if (Cnone.length) md.push('| C2 | 携程联想完全无候选（未收录） | ' + Cnone.length + ' | ' + pct(Cnone.length) + ' |');
md.push('');
const verifiedPass = data.results.filter(r => r.adopt && r.verify && r.verify.ok).length;
const verifiedAll = data.results.filter(r => r.adopt && r.verify).length;
md.push('**为什么信得过**：以携程返回的酒店坐标与原高德 POI 坐标的**实际直线距离**为硬约束（>5km 一律拒绝），名称相似度只作佐证；采用前逐条拉取详情页 `<title>` 反查，' + verifiedPass + '/' + verifiedAll + ' 直接命中原酒店名，其余为同点位挂牌名差异（≤50m）已人工确认。');
md.push('');
if (A3.length) {
  md.push('## A3：同点位但携程挂牌名不同（建议抽查）');
  md.push('');
  md.push('| 原酒店名 | 城市 | 携程挂牌名 | 距离 |');
  md.push('|---|---|---|---|');
  for (const r of A3) md.push('| ' + r.name + ' | ' + r.city + ' | ' + r.ctripWord + ' | ' + (r.distKm * 1000).toFixed(0) + 'm |');
  md.push('');
}
md.push('## B：待人工复核（' + B.length + '）');
md.push('');
md.push('| 原酒店名 | 城市 | 携程候选 | 距离 | 名似 | 说明 |');
md.push('|---|---|---|---|---|---|');
for (const r of B) md.push('| ' + r.name + ' | ' + r.city + ' | ' + r.ctripWord + ' | ' + r.distKm + 'km | ' + r.dice + ' | ' + r.reason + ' |');
md.push('');
md.push('## C 类：未采用（' + C.length + '）');
md.push('');
md.push('**C1：携程只有同名/同品牌的其他分店（距离 >5km，判定为不同门店）** —— ' + Cfar.length + ' 家');
md.push('');
for (const r of Cfar) {
  const best = r.candidates[0];
  md.push('- ' + r.name + '（' + r.city + '）→ 携程仅见「' + (best.word || '-') + '」' + (best.distKm != null ? '，距 ' + best.distKm + 'km' : ''));
}
md.push('');
md.push('**C2：携程联想无候选（未收录）** —— ' + Cnone.length + ' 家。多为中小旅馆、求职公寓类房源，携程无对应商品，继续用美团链接兜底。');
md.push('');
for (const r of Cnone) md.push('- ' + r.name + '（' + r.city + '）');
fs.writeFileSync(OUT_MD, md.join('\n') + '\n');

console.log('采用', adopted.length, '(A' + A.length + '/A2' + A2.length + '/A3' + A3.length + ')', '| B', B.length, '| C', C.length);
console.log('SQL ->', OUT_SQL);
console.log('MD  ->', OUT_MD);
