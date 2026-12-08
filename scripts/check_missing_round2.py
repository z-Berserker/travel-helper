# -*- coding: utf-8 -*-
"""第二轮：前端全部城市 - 库中已有 - 港澳台(高德不支持) = 本轮抓取清单"""
import re, json, subprocess, os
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
for m in re.finditer(r"province:\s*'([^']+)'\s*,\s*cities:\s*\[\s*\]", text):
    cities.add(m.group(1))

out = subprocess.run(
    ['mysql', '-u' + DB_USER, '-p' + DB_PASS, '-N', '--default-character-set=utf8mb4',
     '-e', 'SELECT DISTINCT city FROM wenlv_tourism.hotel WHERE deleted=0;'],
    capture_output=True)
have = {h.strip() for h in out.stdout.decode('utf-8').split() if h.strip()}

ABROAD = {'香港', '澳门', '台北', '台中', '台南', '高雄', '新竹', '嘉义', '基隆', '桃园', '花莲'}
missing = sorted((cities - have) - ABROAD)
print('本轮待抓城市数:', len(missing))
open('scripts/missing_cities_round2.txt', 'w', encoding='utf-8').write(','.join(missing))
print('已写入 scripts/missing_cities_round2.txt')
