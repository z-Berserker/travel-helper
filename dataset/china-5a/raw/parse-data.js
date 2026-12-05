// 解析 4A/3A 景区数据文件，输出为 JSON
const fs = require('fs');
const path = require('path');

const dir = __dirname;
const out4 = path.join(dir, 'attractions4a.json');
const out3 = path.join(dir, 'attractions3a.json');

// 4A: module.exports = [{name, province, city, grade}, ...]
const arr4 = require(path.join(dir, 'attractions4a.js'));
fs.writeFileSync(out4, JSON.stringify(arr4, null, 0), 'utf8');
console.log('4A records:', arr4.length);
console.log('4A sample:', JSON.stringify(arr4[0]));

// 3A: module.exports = [[name, pi, ci], ...].map(...) -> array of {name, province, city, grade}
const arr3 = require(path.join(dir, 'attractions3a.js'));
fs.writeFileSync(out3, JSON.stringify(arr3, null, 0), 'utf8');
console.log('3A records:', arr3.length);
console.log('3A sample:', JSON.stringify(arr3[0]));

// 校验字段
const bad4 = arr4.filter(r => !r.name || !r.grade);
const bad3 = arr3.filter(r => !r.name || !r.grade);
console.log('4A bad records:', bad4.length);
console.log('3A bad records:', bad3.length);