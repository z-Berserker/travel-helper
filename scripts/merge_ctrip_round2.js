// 合并二轮召回结果到主 JSON（去重，标记 grade=R2）
const fs = require('fs');
const path = require('path');
const ROOT = path.resolve(__dirname, '..'); // 项目根：跟随脚本位置，不依赖绝对路径
const JSONP = ROOT + '/dataset/ctrip-match/ctrip-match.json';
const R2P = ROOT + '/dataset/ctrip-match/round2.json';

const data = JSON.parse(fs.readFileSync(JSONP, 'utf8'));
const r2 = JSON.parse(fs.readFileSync(R2P, 'utf8'));

// 已在主表里"已采用或待定"的名字不重复加入
const taken = new Set(data.results.filter(r => r.adopt || r.grade === 'V' || r.grade === 'A3').map(r => r.name));

let added = 0;
for (const x of r2) {
  if (taken.has(x.name)) continue;
  const i = data.results.findIndex(r => r.name === x.name);
  if (i < 0) continue;
  const base = data.results[i];
  if (base.adopt) continue;
  base.adopt = true;
  base.grade = 'R2';
  base.ctripId = String(x.id);
  base.ctripWord = x.word;
  base.ctripCity = base.ctripCity || null;
  base.distKm = x.distKm;
  base.dice = x.dice;
  base.reason = '二轮召回：' + (x.distKm * 1000).toFixed(0) + 'm，关键字「' + x.kw + '」';
  added++;
  console.log('+', x.name, '(' + x.city + ') =>', x.word, x.id, (x.distKm * 1000).toFixed(0) + 'm');
}

data.adopted = data.results.filter(r => r.adopt).length;
data.R2 = data.results.filter(r => r.grade === 'R2').length;
fs.writeFileSync(JSONP, JSON.stringify(data, null, 2));
console.log('\n新增', added, '| 累计采用', data.adopted, '/', data.total);
