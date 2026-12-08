# -*- coding: utf-8 -*-
"""提取前端 FULL_REGIONS 全部可选城市，与库中已有酒店城市对比，输出缺失清单"""
import re, json, subprocess, sys, os
from pathlib import Path

def load_env():
    """复用项目惯例：从 scripts/.env.local 读数据库密码等，不硬编码"""
    env_path = Path(__file__).parent / ".env.local"
    if env_path.exists():
        for line in env_path.read_text(encoding="utf-8").splitlines():
            line = line.strip()
            if line and not line.startswith("#") and "=" in line:
                k, v = line.split("=", 1)
                os.environ.setdefault(k.strip(), v.strip())

load_env()
DB_USER = os.environ.get("DB_USERNAME", "root")
DB_PASS = os.environ.get("DB_PASSWORD", "")

text = open('frontend/src/utils/regions-full.ts', encoding='utf-8').read()
cities = set()
for m in re.finditer(r'cities:\s*\[([^\]]*)\]', text):
    for c in re.findall(r"'([^']+)'", m.group(1)):
        if c.strip():
            cities.add(c.strip())
# 直辖市/特别行政区 cities 为空，城市即省份本身
for m in re.finditer(r"province:\s*'([^']+)'\s*,\s*cities:\s*\[\s*\]", text):
    cities.add(m.group(1))

# 库中已有城市
out = subprocess.run(
    ['mysql', '-u' + DB_USER, '-p' + DB_PASS, '-N', '--default-character-set=utf8mb4',
     '-e', 'SELECT DISTINCT city FROM wenlv_tourism.hotel WHERE deleted=0;'],
    capture_output=True)
have = set(out.stdout.decode('utf-8').split()) if out.stdout else set()
have = {h.strip() for h in have if h.strip()}

missing = sorted(cities - have)
extra = sorted(have - cities)
print('前端可选城市总数:', len(cities))
print('库中已有城市数:', len(have))
print('缺失城市数:', len(missing))
print('缺失清单:', ','.join(missing))
if extra:
    print('库中有但下拉没有的城市:', ','.join(extra))
open('scripts/missing_cities.txt', 'w', encoding='utf-8').write(','.join(missing))
print('已写入 scripts/missing_cities.txt')
